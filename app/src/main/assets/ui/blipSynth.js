const CHARACTER_VOICE_SPECS = {
  miku:  { baseFreq: 520, wave: "triangle", pitch: 1.32, duration: 0.045 },
  rin:   { baseFreq: 580, wave: "square",   pitch: 1.38, duration: 0.042 },
  len:   { baseFreq: 490, wave: "square",   pitch: 1.24, duration: 0.044 },
  luka:  { baseFreq: 410, wave: "sine",     pitch: 1.12, duration: 0.052 },
  kaito: { baseFreq: 250, wave: "triangle", pitch: 0.88, duration: 0.055 },
  meiko: { baseFreq: 330, wave: "sawtooth", pitch: 1.05, duration: 0.048 },
  gumi:  { baseFreq: 460, wave: "triangle", pitch: 1.22, duration: 0.046 },
  teto:  { baseFreq: 505, wave: "square",   pitch: 1.28, duration: 0.045 },
  ia:    { baseFreq: 440, wave: "sine",     pitch: 1.18, duration: 0.050 },
  vy1:   { baseFreq: 360, wave: "triangle", pitch: 1.08, duration: 0.048 }
};

class CodeBlipSynth {
  constructor() {
    this.ctx = null;
    this.lastPlayMs = 0;
  }

  async ensureAudio() {
    const AudioCtx = window.AudioContext || window.webkitAudioContext;
    if (!this.ctx) this.ctx = new AudioCtx();
    if (this.ctx.state === "suspended") {
      await this.ctx.resume();
    }
  }

  playBlipForChar(charId, charText, isEndOfSentence = false) {
    if (!charText || /[\s.,;:'"()-]/.test(charText)) return;
    const now = performance.now();
    if (now - this.lastPlayMs < 42) return;
    this.lastPlayMs = now;

    if (!this.ctx) return;
    const spec = CHARACTER_VOICE_SPECS[charId] || CHARACTER_VOICE_SPECS.miku;

    let mult = spec.pitch + (Math.random() - 0.5) * 0.16;
    if (charText === "?") mult *= 1.25;
    if (charText === "!") mult *= 1.15;
    if (isEndOfSentence) mult *= 0.92;

    const osc = this.ctx.createOscillator();
    const gain = this.ctx.createGain();
    const start = this.ctx.currentTime;
    const dur = spec.duration;

    osc.type = spec.wave;
    osc.frequency.setValueAtTime(spec.baseFreq * mult, start);
    if (charText === "?") {
      osc.frequency.exponentialRampToValueAtTime(spec.baseFreq * mult * 1.2, start + dur);
    }

    gain.gain.setValueAtTime(0.001, start);
    gain.gain.linearRampToValueAtTime(0.07, start + 0.008);
    gain.gain.exponentialRampToValueAtTime(0.001, start + dur);

    osc.connect(gain);
    gain.connect(this.ctx.destination);

    osc.start(start);
    osc.stop(start + dur + 0.005);
  }

  async speakSentence(targetEl, sentence, charId, enabled = true, speedMs = 34) {
    if (enabled) {
      try { await this.ensureAudio(); } catch (_) {}
    }
    targetEl.textContent = "";
    for (let i = 0; i < sentence.length; i++) {
      const ch = sentence[i];
      const isEnd = i === sentence.length - 1;
      targetEl.textContent += ch;
      if (enabled) {
        this.playBlipForChar(charId, ch, isEnd);
      }
      await new Promise(r => setTimeout(r, speedMs));
    }
  }
}

window.codeBlipSynth = new CodeBlipSynth();
