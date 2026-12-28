let audioCtx: AudioContext | null = null;
let masterBus: DynamicsCompressorNode | null = null;
let pinkNoiseBuf: AudioBuffer | null = null;
let whiteNoiseBuf: AudioBuffer | null = null;
let unlockBound = false;

function bindUnlockListeners() {
  if (unlockBound || typeof window === 'undefined') return;
  unlockBound = true;
  const unlock = () => {
    const audio = getAudioContext();
    if (audio && audio.ctx.state === 'suspended') {
      audio.ctx.resume().catch(() => {});
    }
  };
  window.addEventListener('pointerdown', unlock, {passive: true, capture: true});
  window.addEventListener('touchstart', unlock, {passive: true, capture: true});
  window.addEventListener('keydown', unlock, {passive: true, capture: true});
}

if (typeof window !== 'undefined') {
  bindUnlockListeners();
}

function getAudioContext(): {ctx: AudioContext; out: AudioNode} | null {
  if (typeof window === 'undefined') return null;
  bindUnlockListeners();
  if (!audioCtx) {
    const AudioCtx =
      window.AudioContext ||
      (window as unknown as {webkitAudioContext?: typeof AudioContext}).webkitAudioContext;
    if (AudioCtx) {
      audioCtx = new AudioCtx();
    }
  }
  if (!audioCtx) return null;
  if (!masterBus) {
    const comp = audioCtx.createDynamicsCompressor();
    comp.threshold.setValueAtTime(-10, audioCtx.currentTime);
    comp.knee.setValueAtTime(16, audioCtx.currentTime);
    comp.ratio.setValueAtTime(3.2, audioCtx.currentTime);
    comp.attack.setValueAtTime(0.002, audioCtx.currentTime);
    comp.release.setValueAtTime(0.09, audioCtx.currentTime);
    const trim = audioCtx.createGain();
    trim.gain.setValueAtTime(1.15, audioCtx.currentTime);
    comp.connect(trim);
    trim.connect(audioCtx.destination);
    masterBus = comp;
  }
  if (audioCtx.state === 'suspended') {
    audioCtx.resume().catch(() => {});
  }
  return {ctx: audioCtx, out: masterBus};
}

function withUnlockedAudio(enabled: boolean, run: (ctx: AudioContext, out: AudioNode) => void) {
  if (!enabled) return;
  const audio = getAudioContext();
  if (!audio) return;
  if (audio.ctx.state === 'running') {
    run(audio.ctx, audio.out);
    return;
  }
  audio.ctx
    .resume()
    .then(() => {
      if (audio.ctx.state === 'running') {
        run(audio.ctx, audio.out);
      }
    })
    .catch(() => {});
}

function getPinkBuffer(ctx: AudioContext): AudioBuffer {
  if (pinkNoiseBuf && pinkNoiseBuf.sampleRate === ctx.sampleRate) return pinkNoiseBuf;
  const len = Math.floor(ctx.sampleRate * 0.5);
  const buf = ctx.createBuffer(1, len, ctx.sampleRate);
  const data = buf.getChannelData(0);
  let b0 = 0;
  let b1 = 0;
  let b2 = 0;
  for (let i = 0; i < len; i++) {
    const w = Math.random() * 2 - 1;
    b0 = 0.997 * b0 + w * 0.029;
    b1 = 0.985 * b1 + w * 0.032;
    b2 = 0.95 * b2 + w * 0.048;
    data[i] = Math.max(-1, Math.min(1, (b0 + b1 + b2 + w * 0.24) * 1.45));
  }
  pinkNoiseBuf = buf;
  return buf;
}

function getWhiteBuffer(ctx: AudioContext): AudioBuffer {
  if (whiteNoiseBuf && whiteNoiseBuf.sampleRate === ctx.sampleRate) return whiteNoiseBuf;
  const len = Math.floor(ctx.sampleRate * 0.4);
  const buf = ctx.createBuffer(1, len, ctx.sampleRate);
  const data = buf.getChannelData(0);
  for (let i = 0; i < len; i++) {
    data[i] = Math.random() * 2 - 1;
  }
  whiteNoiseBuf = buf;
  return buf;
}

function randomOffset(buf: AudioBuffer, durSec: number): number {
  const maxStart = Math.max(0, buf.duration - durSec - 0.02);
  return Math.random() * maxStart;
}

function scheduleFilteredNoise(
  ctx: AudioContext,
  out: AudioNode,
  buf: AudioBuffer,
  start: number,
  dur: number,
  filterType: BiquadFilterType,
  freqStart: number,
  freqMid: number | null,
  freqEnd: number,
  q: number,
  peakGain: number,
  attack = 0.002,
) {
  const src = ctx.createBufferSource();
  src.buffer = buf;

  const filter = ctx.createBiquadFilter();
  filter.type = filterType;
  filter.Q.setValueAtTime(q, start);
  filter.frequency.setValueAtTime(freqStart, start);
  if (freqMid !== null) {
    filter.frequency.linearRampToValueAtTime(freqMid, start + dur * 0.48);
  }
  filter.frequency.exponentialRampToValueAtTime(Math.max(40, freqEnd), start + dur);

  const gain = ctx.createGain();
  gain.gain.setValueAtTime(0.0001, start);
  gain.gain.linearRampToValueAtTime(peakGain, start + attack);
  gain.gain.exponentialRampToValueAtTime(0.0001, start + dur);

  src.connect(filter);
  filter.connect(gain);
  gain.connect(out);
  src.start(start, randomOffset(buf, dur), dur + 0.02);
  src.stop(start + dur + 0.03);
}

export function triggerHaptic(pattern: 'tap' | 'deal' | 'win' | 'error', enabled: boolean) {
  if (!enabled || typeof navigator === 'undefined' || typeof navigator.vibrate !== 'function') {
    return;
  }
  try {
    if (pattern === 'tap') navigator.vibrate(10);
    else if (pattern === 'deal') navigator.vibrate([7, 20, 9]);
    else if (pattern === 'win') navigator.vibrate([16, 32, 24]);
    else if (pattern === 'error') navigator.vibrate([20, 28, 18]);
  } catch {
    // Ignore unsupported devices
  }
}

/**
 * Realistic cardstock snap onto wool felt:
 * edge click + delayed flat linen slap + air overtone + dull table thump.
 */
export function playCardSnap(enabled: boolean) {
  withUnlockedAudio(enabled, (ctx, out) => {
    const now = ctx.currentTime;
    const pink = getPinkBuffer(ctx);
    const white = getWhiteBuffer(ctx);
    const j = 0.92 + Math.random() * 0.16;

    // 1. Edge corner contact click
    scheduleFilteredNoise(ctx, out, white, now, 0.018, 'bandpass', 2500 * j, null, 1900 * j, 1.35, 0.24, 0.001);
    // 2. Flat cardstock slap hitting wool felt ~5.5ms later
    const slapAt = now + 0.005 + Math.random() * 0.002;
    scheduleFilteredNoise(ctx, out, pink, slapAt, 0.044, 'bandpass', 1650 * j, null, 1080 * j, 0.95, 0.34, 0.0015);
    // 3. Crisp coated-linen air overtone
    scheduleFilteredNoise(ctx, out, white, slapAt, 0.026, 'bandpass', 4200 * j, null, 3100 * j, 1.1, 0.13, 0.001);
    // 4. Dull wood-under-baize felt thump (filtered noise burst, zero sine beep)
    scheduleFilteredNoise(ctx, out, pink, now, 0.042, 'lowpass', 175 * j, null, 95, 0.9, 0.36, 0.002);
  });
}

/**
 * Silky card deal flick: thumb release off deck + sweeping felt glide + soft landing tick.
 */
export function playCardDeal(enabled: boolean, index = 0) {
  withUnlockedAudio(enabled, (ctx, out) => {
    const now = ctx.currentTime + Math.min(index, 12) * 0.04;
    const pink = getPinkBuffer(ctx);
    const white = getWhiteBuffer(ctx);
    const lift = 1 + Math.min(index, 8) * 0.025 + (Math.random() - 0.5) * 0.06;

    // 1. Thumb-edge release flick
    scheduleFilteredNoise(ctx, out, white, now, 0.022, 'bandpass', 3200 * lift, null, 2200 * lift, 1.45, 0.2, 0.0015);
    // 2. Silky card gliding through air / across felt
    scheduleFilteredNoise(ctx, out, pink, now + 0.003, 0.064, 'bandpass', 1150 * lift, 2850 * lift, 1450 * lift, 1.2, 0.25, 0.012);
    // 3. Feather-light landing tick
    scheduleFilteredNoise(ctx, out, pink, now + 0.044, 0.026, 'bandpass', 1600 * lift, null, 980, 1.0, 0.16, 0.002);
  });
}

/**
 * Authentic card flex & air flutter when revealing a face-down card.
 */
export function playCardFlip(enabled: boolean) {
  withUnlockedAudio(enabled, (ctx, out) => {
    const now = ctx.currentTime;
    const pink = getPinkBuffer(ctx);
    const white = getWhiteBuffer(ctx);
    const j = 0.94 + Math.random() * 0.12;

    scheduleFilteredNoise(ctx, out, white, now, 0.02, 'bandpass', 2900 * j, null, 2100 * j, 1.5, 0.18, 0.0015);
    scheduleFilteredNoise(ctx, out, pink, now + 0.004, 0.088, 'bandpass', 920 * j, 2700 * j, 1250 * j, 1.15, 0.24, 0.02);
    scheduleFilteredNoise(ctx, out, pink, now + 0.068, 0.032, 'bandpass', 1420 * j, null, 880, 0.95, 0.18, 0.002);
  });
}

/** Soft reverse felt-slide brush for Undo / Redo. */
export function playCardUndo(enabled: boolean) {
  withUnlockedAudio(enabled, (ctx, out) => {
    const now = ctx.currentTime;
    const pink = getPinkBuffer(ctx);
    const white = getWhiteBuffer(ctx);

    scheduleFilteredNoise(ctx, out, pink, now, 0.086, 'bandpass', 2200, 1450, 920, 1.25, 0.22, 0.018);
    scheduleFilteredNoise(ctx, out, white, now, 0.016, 'bandpass', 1850, null, 1250, 1.4, 0.09, 0.002);
  });
}

/** Crisp clay-composite poker chip clack (dual ceramic micro-transients). */
export function playChipClick(enabled: boolean) {
  withUnlockedAudio(enabled, (ctx, out) => {
    const now = ctx.currentTime;
    const white = getWhiteBuffer(ctx);
    scheduleFilteredNoise(ctx, out, white, now, 0.014, 'highpass', 2800, null, 2600, 0.9, 0.18, 0.001);

    const strike = (at: number, f1: number, f2: number, amp: number) => {
      [f1, f2].forEach((freq, idx) => {
        const osc = ctx.createOscillator();
        const gain = ctx.createGain();
        osc.type = 'sine';
        osc.frequency.setValueAtTime(freq, at);
        gain.gain.setValueAtTime(0.0001, at);
        gain.gain.linearRampToValueAtTime(amp * (idx === 0 ? 1 : 0.65), at + 0.001);
        gain.gain.exponentialRampToValueAtTime(0.0001, at + 0.024);
        osc.connect(gain);
        gain.connect(out);
        osc.start(at);
        osc.stop(at + 0.03);
      });
    };
    strike(now, 3260, 4820, 0.075);
    strike(now + 0.011, 3520, 5260, 0.048);
  });
}

/** Warm muted mahogany double-knock for illegal moves (zero harsh buzz). */
export function playInvalidBuzz(enabled: boolean) {
  withUnlockedAudio(enabled, (ctx, out) => {
    const now = ctx.currentTime;
    const pink = getPinkBuffer(ctx);

    scheduleFilteredNoise(ctx, out, pink, now, 0.055, 'lowpass', 265, null, 140, 2.2, 0.34, 0.002);
    scheduleFilteredNoise(ctx, out, pink, now + 0.058, 0.055, 'lowpass', 215, null, 120, 2.0, 0.28, 0.002);
  });
}

function playParlorBellNote(
  ctx: AudioContext,
  out: AudioNode,
  start: number,
  freq: number,
  decaySec: number,
  amp: number,
) {
  const lp = ctx.createBiquadFilter();
  lp.type = 'lowpass';
  lp.frequency.setValueAtTime(4800, start);
  lp.connect(out);

  const partials: Array<[number, number, number]> = [
    [1.0, 1.0, decaySec],
    [2.002, 0.28, decaySec * 0.56],
    [3.0, 0.09, decaySec * 0.32],
    [4.01, 0.045, 0.08],
  ];
  partials.forEach(([ratio, relAmp, dur]) => {
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = 'sine';
    osc.frequency.setValueAtTime(freq * ratio, start);
    gain.gain.setValueAtTime(0.0001, start);
    gain.gain.linearRampToValueAtTime(amp * relAmp, start + 0.008);
    gain.gain.exponentialRampToValueAtTime(0.0001, start + dur);
    osc.connect(gain);
    gain.connect(lp);
    osc.start(start);
    osc.stop(start + dur + 0.03);
  });
}

/** Shimmering card-riffle sweep + warm ascending parlor bell chord for Spider run clears. */
export function playRunClear(enabled: boolean) {
  withUnlockedAudio(enabled, (ctx, out) => {
    const now = ctx.currentTime;
    const pink = getPinkBuffer(ctx);

    // Subtle card-cascade riffle under the golden chord
    for (let i = 0; i < 6; i++) {
      const t = now + i * 0.032;
      scheduleFilteredNoise(ctx, out, pink, t, 0.026, 'bandpass', 1650 + i * 320, null, 1200 + i * 220, 1.35, 0.12, 0.002);
    }

    const notes = [440, 554.37, 659.25, 880, 1108.73];
    notes.forEach((freq, idx) => {
      playParlorBellNote(ctx, out, now + idx * 0.056, freq, 0.72, 0.085);
    });
  });
}

/** Warm golden parlor bell triad for wins, trumps, and highlights. */
export function playTrumpChime(enabled: boolean) {
  withUnlockedAudio(enabled, (ctx, out) => {
    const now = ctx.currentTime;
    const notes = [523.25, 659.25, 783.99, 1046.5];
    notes.forEach((freq, idx) => {
      playParlorBellNote(ctx, out, now + idx * 0.068, freq, 0.65, 0.095);
    });
  });
}

export function playMatchOutcome(enabled: boolean, won: boolean) {
  if (!enabled) return;
  if (won) {
    playTrumpChime(true);
    return;
  }
  withUnlockedAudio(true, (ctx, out) => {
    const now = ctx.currentTime;
    const notes = [392, 349.23, 293.66, 261.63];
    notes.forEach((freq, idx) => {
      playParlorBellNote(ctx, out, now + idx * 0.105, freq, 0.52, 0.075);
    });
  });
}

export async function requestTurnNotificationPermission(): Promise<'granted' | 'denied' | 'unsupported'> {
  if (typeof window === 'undefined' || !('Notification' in window)) {
    return 'unsupported';
  }
  if (Notification.permission === 'granted') return 'granted';
  try {
    const result = await Notification.requestPermission();
    return result === 'granted' ? 'granted' : 'denied';
  } catch {
    return 'denied';
  }
}

export function dispatchSystemNotification(title: string, body: string) {
  if (typeof window === 'undefined' || !('Notification' in window)) return;
  if (Notification.permission === 'granted') {
    try {
      new Notification(title, {
        body,
        silent: false,
      });
    } catch {
      // Fallback handled by in-app toast
    }
  }
}
