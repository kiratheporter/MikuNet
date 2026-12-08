const DIALOGUE_BANK = {
  welcome: [
    "Hoş geldin! Bugün hangi siteye bakalım?",
    "MikuNet hazır! Güvenli ve keyifli bir gezi olsun.",
    "Beni çağırdın mı? Köşede seni bekliyorum!"
  ],
  httpWarning: [
    "Dikkat! Bu site HTTPS değil, HTTP kullanıyor! Şifre veya özel bilgi girme!",
    "Uyarı! Bağlantı şifresiz (HTTP). Verilerin başkalarınca görülebilir!",
    "Hey! Bu adres HTTPS korumalı değil, dikkatli ol!"
  ],
  httpsSafe: [
    "HTTPS bağlantısı aktif, sayfa açılıyor!",
    "Güvenli bağlantı kuruldu, bakalım ne varmış?",
    "Şifreli tünel tamam, site yükleniyor!"
  ],
  downloadStart: [
    "Dosyayı önce VirusTotal ile kontrol ediyorum, bekle biraz!",
    "Güvenlik taraması başladı, zararlı bir şey çıkarsa durdururum!",
    "İndirmeden önce dosyayı bir yoklayalım..."
  ],
  downloadSafe: [
    "Temiz görünüyor! Dosya İndirilenler'e kaydedildi.",
    "VirusTotal'dan onay çıktı, güvenle kullanabilirsin!"
  ],
  downloadDanger: [
    "ALARM! Dosyada zararlı veya şüpheli tespit edildi, indirmeyi iptal ettim!",
    "Sakın açma! VirusTotal bu dosyayı tehlikeli buldu ve engelledim!"
  ],
  characterSwitch: [
    "Artık ben devredeyim! Hazırsan devam edelim.",
    "Yeni karakter aktif! Bip-bip, sesim nasıl?"
  ],
  idle: [
    "Bip-bip... Hâlâ buradayım, istersen yeni bir site açabiliriz.",
    "Köşede zıplamak bayağı eğlenceliymiş!",
    "Tracker engelleyici açık, iz sürücüleri uzak tutuyorum."
  ]
};

function pickPresetMessage(category, extraText = "") {
  const pool = DIALOGUE_BANK[category] || DIALOGUE_BANK.idle;
  const line = pool[Math.floor(Math.random() * pool.length)];
  return extraText ? `${line} (${extraText})` : line;
}

window.pickPresetMessage = pickPresetMessage;
