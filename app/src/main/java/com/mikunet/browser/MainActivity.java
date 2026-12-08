package com.mikunet.browser;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private WebView uiWebView;
    private final ExecutorService ioPool = Executors.newCachedThreadPool();

    private static final Set<String> TRACKER_DOMAINS = new HashSet<>(Arrays.asList(
            "doubleclick.net",
            "googletagmanager.com",
            "google-analytics.com",
            "scorecardresearch.com",
            "adservice.google.com",
            "ads.yahoo.com",
            "bat.bing.com"
    ));

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        uiWebView = new WebView(this);
        setContentView(uiWebView);

        WebSettings s = uiWebView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);

        uiWebView.addJavascriptInterface(new MikuBridge(), "MikuNative");

        uiWebView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String host = uri.getHost() != null ? uri.getHost().toLowerCase() : "";
                for (String tracker : TRACKER_DOMAINS) {
                    if (host.equals(tracker) || host.endsWith("." + tracker)) {
                        return new WebResourceResponse(
                                "text/plain",
                                "UTF-8",
                                new ByteArrayInputStream(new byte[0])
                        );
                    }
                }
                return super.shouldInterceptRequest(view, request);
            }
        });

        uiWebView.loadUrl("file:///android_asset/ui/index.html");
    }

    public class MikuBridge {

        @JavascriptInterface
        public void scanAndDownload(String fileUrl, String fileName, String vtApiKey, boolean blockTrackers) {
            ioPool.execute(() -> {
                try {
                    URL url = new URL(fileUrl);
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(20000);
                    if (blockTrackers) {
                        conn.setRequestProperty("DNT", "1");
                    }
                    conn.connect();

                    File tempDir = new File(getCacheDir(), "vt_scans");
                    if (!tempDir.exists()) tempDir.mkdirs();
                    File tempFile = new File(tempDir, System.currentTimeMillis() + "_" + fileName);

                    MessageDigest digest = MessageDigest.getInstance("SHA-256");
                    byte[] buffer = new byte[8192];
                    int read;
                    try (InputStream in = conn.getInputStream();
                         FileOutputStream out = new FileOutputStream(tempFile)) {
                        while ((read = in.read(buffer)) != -1) {
                            digest.update(buffer, 0, read);
                            out.write(buffer, 0, read);
                        }
                    }

                    StringBuilder sha256 = new StringBuilder();
                    for (byte b : digest.digest()) {
                        sha256.append(String.format("%02x", b));
                    }

                    boolean safeToSave = true;
                    String statusMsg = "Dosya tarandı ve güvenli görünüyor.";

                    if (vtApiKey != null && !vtApiKey.trim().isEmpty()) {
                        URL vtUrl = new URL("https://www.virustotal.com/api/v3/files/" + sha256);
                        HttpURLConnection vtConn = (HttpURLConnection) vtUrl.openConnection();
                        vtConn.setRequestMethod("GET");
                        vtConn.setRequestProperty("x-apikey", vtApiKey.trim());
                        vtConn.setConnectTimeout(12000);
                        vtConn.setReadTimeout(12000);

                        int code = vtConn.getResponseCode();
                        if (code == 200) {
                            try (InputStream vtIn = vtConn.getInputStream()) {
                                String body = new String(vtIn.readAllBytes());
                                JSONObject json = new JSONObject(body);
                                JSONObject stats = json.getJSONObject("data")
                                        .getJSONObject("attributes")
                                        .getJSONObject("last_analysis_stats");
                                int malicious = stats.optInt("malicious", 0);
                                int suspicious = stats.optInt("suspicious", 0);
                                if (malicious > 0 || suspicious > 0) {
                                    safeToSave = false;
                                    statusMsg = "VirusTotal UYARISI! Zararlı/şüpheli tespit (" + malicious + " zararlı). İndirme engellendi!";
                                } else {
                                    statusMsg = "VirusTotal temiz! (" + fileName + ") İndiriliyor...";
                                }
                            }
                        } else {
                            statusMsg = "VirusTotal'da hash kaydı bulunamadı (" + code + "). Yine de kaydediliyor.";
                        }
                    }

                    if (!safeToSave) {
                        if (tempFile.exists()) tempFile.delete();
                        notifyUi(false, statusMsg);
                        return;
                    }

                    File outDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    if (!outDir.exists()) outDir.mkdirs();
                    File finalFile = new File(outDir, fileName);
                    try (InputStream in = new FileInputStream(tempFile);
                         FileOutputStream out = new FileOutputStream(finalFile)) {
                        while ((read = in.read(buffer)) != -1) {
                            out.write(buffer, 0, read);
                        }
                    }
                    if (tempFile.exists()) tempFile.delete();

                    notifyUi(true, statusMsg);
                } catch (Exception e) {
                    notifyUi(false, "İndirme/tarama hatası: " + e.getMessage());
                }
            });
        }

        private void notifyUi(boolean ok, String msg) {
            runOnUiThread(() -> {
                Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show();
                String escaped = msg.replace("\\", "\\\\").replace("'", "\\'");
                uiWebView.evaluateJavascript(
                        "window.onDownloadScanResult && window.onDownloadScanResult(" + ok + ", '" + escaped + "');",
                        null
                );
            });
        }
    }

    @Override
    protected void onDestroy() {
        ioPool.shutdownNow();
        super.onDestroy();
    }
}
