const VOCALOID_CHARACTERS = [
  { id: "miku",  name: "Hatsune Miku",  color: "#39C5BB" },
  { id: "rin",   name: "Kagamine Rin",  color: "#FFA500" },
  { id: "len",   name: "Kagamine Len",  color: "#FFE211" },
  { id: "luka",  name: "Megurine Luka", color: "#F78DA7" },
  { id: "kaito", name: "Kaito",         color: "#0033CC" },
  { id: "meiko", name: "Meiko",         color: "#D80000" },
  { id: "gumi",  name: "GUMI",          color: "#70C800" },
  { id: "teto",  name: "Kasane Teto",   color: "#E03C5A" },
  { id: "ia",    name: "IA",            color: "#D8A7E5" },
  { id: "vy1",   name: "VY1",           color: "#7A4988" }
];

const SEARCH_URLS = {
  duckduckgo: "https://duckduckgo.com/?q=",
  google:     "https://www.google.com/search?q=",
  yandex:     "https://yandex.com/search/?text=",
  bing:       "https://www.bing.com/search?q=",
  brave:      "https://search.brave.com/search?q=",
  startpage:  "https://www.startpage.com/do/search?query="
};

const DEFAULT_STATE = {
  onboarded: false,
  profile: {
    name: "",
    usePassword: false,
    password: "",
    useAvatar: false,
    avatarData: ""
  },
  settings: {
    characterId: "miku",
    searchEngine: "duckduckgo",
    cornerRadius: 18,
    fontFamily: "'Fredoka', sans-serif",
    uiScale: 1.0,
    chibiEnabled: true,
    blipEnabled: true,
    trackerBlock: true,
    vtApiKey: ""
  },
  extensions: []
};

function cloneDefaultState() {
  return JSON.parse(JSON.stringify(DEFAULT_STATE));
}

let state = loadState();
let unlockedThisSession = false;

function loadState() {
  try {
    const raw = localStorage.getItem("mikunet_v1");
    if (!raw) return cloneDefaultState();
    const parsed = JSON.parse(raw);
    return {
      ...cloneDefaultState(),
      ...parsed,
      profile: { ...DEFAULT_STATE.profile, ...(parsed.profile || {}) },
      settings: { ...DEFAULT_STATE.settings, ...(parsed.settings || {}) },
      extensions: Array.isArray(parsed.extensions) ? parsed.extensions : []
    };
  } catch (_) {
    return cloneDefaultState();
  }
}

function saveState() {
  localStorage.setItem("mikunet_v1", JSON.stringify(state));
}

function getActiveChar() {
  return VOCALOID_CHARACTERS.find(c => c.id === state.settings.characterId) || VOCALOID_CHARACTERS[0];
}

async function say(message) {
  const ch = getActiveChar();
  document.getElementById("active-char-name").textContent = ch.name;
  const banner = document.getElementById("speech-text");
  if (window.codeBlipSynth) {
    await window.codeBlipSynth.speakSentence(banner, message, ch.id, state.settings.blipEnabled, 32);
  } else {
    banner.textContent = message;
  }
}

function applyAllSettings() {
  const ch = getActiveChar();
  const root = document.documentElement;
  const rgb = hexToRgb(ch.color);

  root.style.setProperty("--accent", ch.color);
  root.style.setProperty("--accent-soft", `rgba(${rgb.r}, ${rgb.g}, ${rgb.b}, 0.16)`);
  root.style.setProperty("--radius", `${state.settings.cornerRadius}px`);
  root.style.setProperty("--font", state.settings.fontFamily);
  root.style.setProperty("--scale", state.settings.uiScale);

  document.getElementById("header-username").textContent = state.profile.name || "Misafir";
  const avatarEl = document.getElementById("header-avatar");
  if (state.profile.useAvatar && state.profile.avatarData) {
    avatarEl.src = state.profile.avatarData;
    avatarEl.classList.remove("hidden");
  } else {
    avatarEl.classList.add("hidden");
  }

  const chibi = document.getElementById("chibi");
  chibi.src = `../chibis/${ch.id}.png`;
  chibi.style.display = state.settings.chibiEnabled ? "block" : "none";

  document.getElementById("privacy-badge").textContent =
    state.settings.trackerBlock ? "Tracker Korumalı" : "Standart Ağ";

  syncSettingsInputs();
  renderExtensions();
  saveState();
}

function hexToRgb(hex) {
  const clean = hex.replace("#", "");
  const num = parseInt(clean, 16);
  return { r: (num >> 16) & 255, g: (num >> 8) & 255, b: num & 255 };
}

function syncSettingsInputs() {
  document.getElementById("set-character").value = state.settings.characterId;
  document.getElementById("set-engine").value = state.settings.searchEngine;
  document.getElementById("set-radius").value = state.settings.cornerRadius;
  document.getElementById("val-radius").textContent = state.settings.cornerRadius;
  document.getElementById("set-font").value = state.settings.fontFamily;
  document.getElementById("set-scale").value = Math.round(state.settings.uiScale * 100);
  document.getElementById("val-scale").textContent = Math.round(state.settings.uiScale * 100);
  document.getElementById("set-chibi").checked = state.settings.chibiEnabled;
  document.getElementById("set-blip").checked = state.settings.blipEnabled;
  document.getElementById("set-tracker-block").checked = state.settings.trackerBlock;
  document.getElementById("set-vt-key").value = state.settings.vtApiKey || "";
}

function populateCharacterSelect() {
  const sel = document.getElementById("set-character");
  sel.innerHTML = "";
  for (const c of VOCALOID_CHARACTERS) {
    const opt = document.createElement("option");
    opt.value = c.id;
    opt.textContent = c.name;
    sel.appendChild(opt);
  }
}

function navigateTo(rawInput) {
  const trimmed = (rawInput || "").trim();
  if (!trimmed) return;

  let targetUrl = trimmed;
  if (!/^https?:\/\//i.test(targetUrl)) {
    if (/^[a-z0-9-]+\.[a-z]{2,}(\/.*)?$/i.test(targetUrl)) {
      targetUrl = "https://" + targetUrl;
    } else {
      const base = SEARCH_URLS[state.settings.searchEngine] || SEARCH_URLS.duckduckgo;
      targetUrl = base + encodeURIComponent(targetUrl);
    }
  }

  if (targetUrl.toLowerCase().startsWith("http://")) {
    const ch = getActiveChar();
    say(window.pickPresetMessage ? window.pickPresetMessage("httpWarning", targetUrl) : `Dikkat! ${targetUrl} HTTP kullanıyor!`);
    alert(`${ch.name} Uyarısı:\nBu site HTTPS yerine HTTP kullanıyor!`);
  } else {
    say(window.pickPresetMessage ? window.pickPresetMessage("httpsSafe") : "Sayfa açılıyor...");
  }

  const frame = document.getElementById("browser-frame");
  frame.onload = () => injectExtensionsIntoFrame(frame);
  frame.src = targetUrl;
}

function injectExtensionsIntoFrame(frame) {
  try {
    const doc = frame.contentDocument || frame.contentWindow?.document;
    if (!doc) return;
    for (const ext of state.extensions) {
      if (!ext.enabled) continue;
      const script = doc.createElement("script");
      script.textContent = ext.code;
      doc.body?.appendChild(script);
    }
  } catch (_) {}
}

function renderExtensions() {
  const ul = document.getElementById("ext-list");
  ul.innerHTML = "";
  state.extensions.forEach((ext, idx) => {
    const li = document.createElement("li");
    li.className = "ext-item";

    const span = document.createElement("span");
    span.textContent = ext.name;

    const toggle = document.createElement("input");
    toggle.type = "checkbox";
    toggle.checked = !!ext.enabled;
    toggle.addEventListener("change", () => {
      state.extensions[idx].enabled = toggle.checked;
      saveState();
    });

    li.appendChild(span);
    li.appendChild(toggle);
    ul.appendChild(li);
  });
}

let chibiX = 16;
let chibiDir = 1;
let chibiPhase = 0;

function startChibiLoop() {
  setInterval(() => {
    const chibi = document.getElementById("chibi");
    if (!chibi || !state.settings.chibiEnabled) return;

    chibiPhase += 0.08;
    const maxX = Math.max(24, window.innerWidth - 94);
    chibiX += chibiDir * 0.72;

    if (chibiX >= maxX) {
      chibiX = maxX;
      chibiDir = -1;
    } else if (chibiX <= 16) {
      chibiX = 16;
      chibiDir = 1;
    }

    const hopY = Math.abs(Math.sin(chibiPhase * 2.1)) * 12;
    const squashX = 1 + Math.sin(chibiPhase * 4.2) * 0.11;
    const squashY = 1 - Math.sin(chibiPhase * 4.2) * 0.11;
    const face = chibiDir === -1 ? -1 : 1;

    chibi.style.transform =
      `translate3d(${chibiX}px, ${-hopY}px, 0) scale(${squashX * face}, ${squashY})`;
  }, 16);
}

window.onDownloadScanResult = function (ok, msg) {
  if (!ok && msg.includes("UYARISI")) {
    say(window.pickPresetMessage ? window.pickPresetMessage("downloadDanger", msg) : msg);
  } else if (ok) {
    say(window.pickPresetMessage ? window.pickPresetMessage("downloadSafe", msg) : msg);
  } else {
    say(msg);
  }
};

window.addEventListener("DOMContentLoaded", () => {
  populateCharacterSelect();
  applyAllSettings();
  startChibiLoop();

  if (!state.onboarded) {
    document.getElementById("onboarding-modal").classList.add("open");
  } else if (state.profile.usePassword && state.profile.password && !unlockedThisSession) {
    document.getElementById("lock-modal").classList.add("open");
  } else {
    say(window.pickPresetMessage ? window.pickPresetMessage("welcome", state.profile.name || "") : `Hoş geldin ${state.profile.name || "arkadaşım"}!`);
  }

  document.getElementById("ob-use-pass").addEventListener("change", (e) => {
    document.getElementById("ob-pass").classList.toggle("hidden", !e.target.checked);
  });

  document.getElementById("ob-use-avatar").addEventListener("change", (e) => {
    document.getElementById("ob-avatar-file").classList.toggle("hidden", !e.target.checked);
  });

  document.getElementById("ob-avatar-file").addEventListener("change", (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      state.profile.avatarData = reader.result;
    };
    reader.readAsDataURL(file);
  });

  document.getElementById("btn-finish-ob").addEventListener("click", () => {
    const nameVal = document.getElementById("ob-name").value.trim() || "MikuFan";
    const usePass = document.getElementById("ob-use-pass").checked;
    const passVal = document.getElementById("ob-pass").value;
    const useAvatar = document.getElementById("ob-use-avatar").checked;

    state.profile.name = nameVal;
    state.profile.usePassword = usePass && passVal.length > 0;
    state.profile.password = usePass ? passVal : "";
    state.profile.useAvatar = useAvatar && !!state.profile.avatarData;
    state.onboarded = true;
    unlockedThisSession = true;

    document.getElementById("onboarding-modal").classList.remove("open");
    applyAllSettings();
    say(window.pickPresetMessage ? window.pickPresetMessage("welcome", state.profile.name) : `Merhaba ${state.profile.name}!`);
  });

  document.getElementById("btn-unlock").addEventListener("click", () => {
    const entered = document.getElementById("lock-pass-input").value;
    if (entered === state.profile.password) {
      unlockedThisSession = true;
      document.getElementById("lock-modal").classList.remove("open");
      say(window.pickPresetMessage ? window.pickPresetMessage("welcome", state.profile.name) : "Hoş geldin!");
    } else {
      document.getElementById("lock-error").textContent = "Şifre hatalı!";
    }
  });

  document.getElementById("url-form").addEventListener("submit", (e) => {
    e.preventDefault();
    navigateTo(document.getElementById("url-input").value);
  });

  document.getElementById("btn-menu").addEventListener("click", () => {
    document.getElementById("settings-panel").classList.add("open");
  });
  document.getElementById("btn-close-settings").addEventListener("click", () => {
    document.getElementById("settings-panel").classList.remove("open");
  });
  document.getElementById("btn-ext").addEventListener("click", () => {
    document.getElementById("ext-panel").classList.add("open");
  });
  document.getElementById("btn-close-ext").addEventListener("click", () => {
    document.getElementById("ext-panel").classList.remove("open");
  });

  document.getElementById("set-character").addEventListener("change", (e) => {
    state.settings.characterId = e.target.value;
    applyAllSettings();
    say(window.pickPresetMessage ? window.pickPresetMessage("characterSwitch", getActiveChar().name) : `${getActiveChar().name} seçildi!`);
  });

  document.getElementById("set-engine").addEventListener("change", (e) => {
    state.settings.searchEngine = e.target.value;
    applyAllSettings();
  });

  document.getElementById("set-radius").addEventListener("input", (e) => {
    state.settings.cornerRadius = Number(e.target.value);
    applyAllSettings();
  });

  document.getElementById("set-font").addEventListener("change", (e) => {
    state.settings.fontFamily = e.target.value;
    applyAllSettings();
  });

  document.getElementById("set-scale").addEventListener("input", (e) => {
    state.settings.uiScale = Number(e.target.value) / 100;
    applyAllSettings();
  });

  document.getElementById("set-chibi").addEventListener("change", (e) => {
    state.settings.chibiEnabled = e.target.checked;
    applyAllSettings();
  });

  document.getElementById("set-blip").addEventListener("change", (e) => {
    state.settings.blipEnabled = e.target.checked;
    applyAllSettings();
  });

  document.getElementById("set-tracker-block").addEventListener("change", (e) => {
    state.settings.trackerBlock = e.target.checked;
    applyAllSettings();
  });

  document.getElementById("set-vt-key").addEventListener("change", (e) => {
    state.settings.vtApiKey = e.target.value.trim();
    applyAllSettings();
  });

  document.getElementById("btn-add-ext").addEventListener("click", () => {
    const name = document.getElementById("ext-name").value.trim();
    const code = document.getElementById("ext-code").value.trim();
    if (!name || !code) return;
    state.extensions.push({ name, code, enabled: true });
    document.getElementById("ext-name").value = "";
    document.getElementById("ext-code").value = "";
    applyAllSettings();
    say(`${name} eklentisi eklendi!`);
  });

  document.getElementById("btn-test-dl").addEventListener("click", () => {
    const dlUrl = document.getElementById("test-dl-url").value.trim();
    if (!dlUrl) return;
    const parts = dlUrl.split("/").pop()?.split("?")[0] || "indirilen_dosya.bin";
    if (window.MikuNative && window.MikuNative.scanAndDownload) {
      say(window.pickPresetMessage ? window.pickPresetMessage("downloadStart", parts) : "Dosya taranıyor...");
      window.MikuNative.scanAndDownload(
        dlUrl,
        parts,
        state.settings.vtApiKey || "",
        !!state.settings.trackerBlock
      );
    } else {
      say("Bu özellik Android APK içinde çalışır.");
    }
  });

  const discordUrl = "https://discord.gg/ZnjxcD7qSC";
  document.getElementById("discord-invite-link")?.addEventListener("click", (e) => {
    e.preventDefault();
    navigateTo(discordUrl);
  });

  document.getElementById("btn-copy-discord")?.addEventListener("click", async () => {
    try {
      if (navigator.clipboard && navigator.clipboard.writeText) {
        await navigator.clipboard.writeText(discordUrl);
      } else {
        const tmp = document.createElement("textarea");
        tmp.value = discordUrl;
        document.body.appendChild(tmp);
        tmp.select();
        document.execCommand("copy");
        document.body.removeChild(tmp);
      }
      say("MikuNet Browser Discord bağlantısı kopyalandı!");
    } catch (_) {
      say("Bağlantı: https://discord.gg/ZnjxcD7qSC");
    }
  });

  setInterval(() => {
    const panelOpen =
      document.getElementById("settings-panel")?.classList.contains("open") ||
      document.getElementById("ext-panel")?.classList.contains("open");
    const locked = document.getElementById("lock-modal")?.classList.contains("open");
    if (!panelOpen && !locked && state.onboarded && window.pickPresetMessage) {
      say(window.pickPresetMessage("idle"));
    }
  }, 35000);
});
