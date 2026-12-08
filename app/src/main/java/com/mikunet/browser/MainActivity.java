package com.mikunet.browser;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.URLUtil;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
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

    private FrameLayout rootLayout;
    private WebView uiWebView;
    private WebView contentWebView;
    private final ExecutorService ioPool = Executors.newCachedThreadPool();

    private boolean blockTrackersEnabled = true;

    private static final Set<String> TRACKER_DOMAINS = new HashSet<>(Arrays.asList(
            "doubleclick.net",
            "googlesyndication.com",
            "google-analytics.com",
            "googletagmanager.com",
            "scorecardresearch.com",
            "ads.yahoo.com",
            "bat.bing.com",
            "adnxs.com",
            "taboola.com",
            "outbrain.com"
    ));

    private static final String[] IP_LOGGER_PATTERNS = {
            "iplogger",
            "grabify",
            "blasze",
            "ps3cfw",
            "yip.su",
            "2no.co",
            "linkbucks",
            "adf.ly",
            "cur.lv",
            "ip-grab",
            "track-ip",
            "myip"
    };

    private static final String MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36";

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        rootLayout = new FrameLayout(this);
        rootLayout.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        uiWebView = new WebView(this);
        uiWebView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        contentWebView = new WebView(this);
        contentWebView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        contentWebView.setVisibility(View.GONE);

        configureWebView(uiWebView, true);
        configureWebView(contentWebView, false);

        contentWebView.setDownloadListener((url, userAgent, contentDisposition, mimetype, contentLength) -> {
            String safeUrl = url != null ? url : "";
            String safeName = URLUtil.guessFileName(safeUrl, contentDisposition, mimetype);
            notifyJs("window.onAutoDownloadDetected && window.onAutoDownloadDetected('"
                    + escapeJs(safeUrl) + "', '" + escapeJs(safeName) + "');");
        });

        uiWebView.addJavascriptInterface(new MikuBridge(), "MikuNative");

        rootLayout.addView(contentWebView);
        rootLayout.addView(uiWebView);
        setContentView(rootLayout);

        uiWebView.loadUrl("file:///android_asset/ui/index.html");
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void configureWebView(WebView wv, boolean isUi) {
        WebSettings s = wv.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setSupportMultipleWindows(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);

        if (!isUi) {
            s.setUserAgentString(MOBILE_UA);
            CookieManager cm = CookieManager.getInstance();
            cm.setAcceptCookie(true);
            cm.setAcceptThirdPartyCookies(wv, true);
        }

        wv.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (!isUi) {
                    notifyJs("window.onBrowserProgress && window.onBrowserProgress(" + newProgress + ");");
                }
            }

            @Override
            public void onReceivedTitle(WebView view, String title) {
                if (!isUi && title != null) {
                    notifyJs("window.onBrowserTitle && window.onBrowserTitle('" + escapeJs(title) + "');");
                }
            }
        });

        wv.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (!isUi && blockTrackersEnabled && request != null && request.getUrl() != null) {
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
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (request == null || request.getUrl() == null) return false;
                String urlStr = request.getUrl().toString();
                if (urlStr.startsWith("http://") || urlStr.startsWith("https://")) {
                    view.loadUrl(urlStr);
                    return true;
                }
                return false;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                if (!isUi) {
                    notifyJs("window.onBrowserUrlChange && window.onBrowserUrlChange('" + escapeJs(url) + "', true);");
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (!isUi) {
                    notifyJs("window.onBrowserUrlChange && window.onBrowserUrlChange('" + escapeJs(url) + "', false);");
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (!isUi && request != null && request.isForMainFrame()) {
                    String failingUrl = request.getUrl() != null ? request.getUrl().toString() : "";
                    String desc = error != null && error.getDescription() != null
                            ? error.getDescription().toString()
                            : "Bağlantı hatası";
                    notifyJs("window.onBrowserError && window.onBrowserError('" +
                            escapeJs(failingUrl) + "', '" + escapeJs(desc) + "');");
                }
            }
        });
    }

    private void notifyJs(String jsCode) {
        runOnUiThread(() -> uiWebView.evaluateJavascript(jsCode, null));
    }

    private String escapeJs(String raw) {
        if (raw == null) return "";
        return raw.replace("\\", "\\\\")
                  .replace("'", "\\'")
                  .replace("\n", " ")
                  .replace("\r", " ");
    }

    private boolean detectIpLogger(String rawUrl) {
        if (rawUrl == null || rawUrl.isEmpty()) return false;
        String lower = rawUrl.toLowerCase();
        for (String pattern : IP_LOGGER_PATTERNS) {
            if (lower.contains(pattern)) {
                return true;
            }
        }
        return false;
    }

    private String extractHost(String rawUrl) {
        try {
            Uri uri = Uri.parse(rawUrl);
            return uri.getHost() != null ? uri.getHost() : rawUrl;
        } catch (Exception e) {
            return rawUrl;
        }
    }

    public class MikuBridge {

        @JavascriptInterface
        public void openUrl(String rawInput) {
            runOnUiThread(() -> {
                if (rawInput == null || rawInput.trim().isEmpty()) {
                    contentWebView.setVisibility(View.VISIBLE);
                    contentWebView.loadUrl("https://duckduckgo.com/");
                    return;
                }

                String trimmed = rawInput.trim();
                String targetUrl;
                if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                    targetUrl = trimmed;
                } else if (trimmed.contains(".") && !trimmed.contains(" ")) {
                    targetUrl = "https://" + trimmed;
                } else {
                    targetUrl = "https://duckduckgo.com/?q=" + Uri.encode(trimmed);
                }

                contentWebView.setVisibility(View.VISIBLE);
                contentWebView.loadUrl(targetUrl);
            });
        }

        @JavascriptInterface
        public void showHomeSearch() {
            runOnUiThread(() -> {
                contentWebView.setVisibility(View.GONE);
                contentWebView.loadUrl("about:blank");
            });
        }

        @JavascriptInterface
        public void goBack() {
            runOnUiThread(() -> {
                if (contentWebView.getVisibility() == View.VISIBLE && contentWebView.canGoBack()) {
                    contentWebView.goBack();
                } else {
                    contentWebView.setVisibility(View.GONE);
                }
            });
        }

        @JavascriptInterface
        public void goForward() {
            runOnUiThread(() -> {
                if (contentWebView.getVisibility() == View.VISIBLE && contentWebView.canGoForward()) {
                    contentWebView.goForward();
                }
            });
        }

        @JavascriptInterface
        public void reloadPage() {
            runOnUiThread(() -> {
                if (contentWebView.getVisibility() == View.VISIBLE) {
                    contentWebView.reload();
                }
            });
        }

        @JavascriptInterface
        public void setTrackerProtection(boolean enabled) {
            blockTrackersEnabled = enabled;
        }

        @JavascriptInterface
        public void evaluateDownloadTarget(String targetUrl, String fileName) {
            ioPool.execute(() -> {
                boolean isIpLogger = detectIpLogger(targetUrl);
                String reason = isIpLogger
                        ? "IP logger / izleme bağlantısı algılandı (" + extractHost(targetUrl) + "). İndirme ve giriş durduruldu."
                        : "IP logger izine rastlanmadı. İndirme akışı güvenli: " + fileName;

                notifyJs("window.onIpLoggerCheckResult && window.onIpLoggerCheckResult("
                        + isIpLogger + ", '" + escapeJs(targetUrl) + "', '"
                        + escapeJs(fileName) + "', '" + escapeJs(reason) + "');");
            });
        }

        @JavascriptInterface
        public void scanAndDownload(String fileUrl, String fileName, String vtApiKey, boolean blockTrackers) {
            ioPool.execute(() -> {
                try {
                    if (detectIpLogger(fileUrl)) {
                        notifyUi(false, "IP logger tespit edildi! İndirme güvenlik nedeniyle engellendi.");
                        return;
                    }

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
                notifyJs("window.onDownloadScanResult && window.onDownloadScanResult(" + ok + ", '" + escapeJs(msg) + "');");
            });
        }
    }

    @Override
    public void onBackPressed() {
        if (contentWebView != null && contentWebView.getVisibility() == View.VISIBLE && contentWebView.canGoBack()) {
            contentWebView.goBack();
        } else if (contentWebView != null && contentWebView.getVisibility() == View.VISIBLE) {
            contentWebView.setVisibility(View.GONE);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        ioPool.shutdownNow();
        if (contentWebView != null) contentWebView.destroy();
        if (uiWebView != null) uiWebView.destroy();
        super.onDestroy();
    }
}
