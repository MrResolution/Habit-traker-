// The music of the fox celebrations: short acoustic pieces that follow what each fox does.
//
//   node app-animations/fox-music.mjs <folder> [gym meditation ...]     writes <folder>/<name>.wav
//
// Everything is computed here, so there are no samples to license. Times are seconds from the start of the clip.
// Every fox plays the same rising three-note motif (a fourth, then a third) as its headline appears.
import fs from 'node:fs';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { pathToFileURL } from 'node:url';

const SR = 48000, TAU = Math.PI * 2;
const LOUDNESS = -23, PEAK = -4;                                // LUFS and dBFS: under the user's own music, not over it
const PAD = .5;                                                 // the bowed strings stay behind the melody
const hz = m => 440 * 2 ** ((m - 69) / 12);
const NOTE = { C: 0, D: 2, E: 4, F: 5, G: 7, A: 9, B: 11 };
const midi = n => { const [, l, a, o] = n.match(/^([A-G])([#b]?)(\d)$/); return NOTE[l] + (a === '#' ? 1 : a === 'b' ? -1 : 0) + 12 * (+o + 1); };

// Partials are [frequency ratio, level, how much faster than the fundamental it dies away]
const strings = (count, slope, pluckedAt, stiffness) => Array.from({ length: count }, (_, i) => {
  const n = i + 1;
  return [n * Math.sqrt(1 + stiffness * n * n), Math.abs(Math.sin(Math.PI * n * pluckedAt)) / n ** slope, 1 + .28 * (n - 1)];
});
const INSTRUMENTS = {
  marimba: { partials: [[1, 1, 1], [3.93, .24, 2.8], [9.4, .04, 7]], ring: 1.5, attack: .005, knock: .05, send: .3 },
  kalimba: { partials: [[1, 1, 1], [2.004, .24, 1.5], [5.42, .08, 4.5], [8.2, .02, 8]], ring: 2.1, attack: .004, knock: .025, send: .42 },
  piano: { partials: strings(10, 1.35, .13, .00035), ring: 3.2, attack: .009, knock: .05, send: .36, unison: 1.1 },   // a felt piano: soft hammers
  harp: { partials: strings(10, 1.25, .31, .00008), ring: 2.4, attack: .004, knock: .015, send: .45, unison: .5 },
  bass: { partials: strings(7, 1.25, .22, .0001).map(([n, level, damp], i) => [n, i ? level : level * .5, damp]), ring: 1.5, attack: .012, knock: .03, send: .12 },
  bowl: { partials: [[1, 1, 1], [1.003, .6, 1], [2.71, .2, 1.7], [5.15, .045, 3]], ring: 5, attack: .03, knock: 0, send: .5 },
};

class Piece {
  constructor(seconds) {
    this.n = Math.round(seconds * SR); this.seed = 11;
    [this.l, this.r, this.sl, this.sr] = Array.from({ length: 4 }, () => new Float64Array(this.n));
  }
  random() { this.seed = (this.seed * 16807) % 2147483647; return this.seed / 2147483647; }
  mix(i, v, pan, send) {
    const a = (pan + 1) * Math.PI / 4, l = v * Math.cos(a), r = v * Math.sin(a);
    this.l[i] += l; this.r[i] += r; this.sl[i] += l * send; this.sr[i] += r * send;
  }
  // One struck or plucked note. Harder notes are brighter, as on the real thing.
  play(name, t, note, level, pan = 0) {
    const ins = INSTRUMENTS[name], f = hz(midi(note)), start = Math.round((t + (this.random() - .5) * .006) * SR);
    const ring = ins.ring * (220 / f) ** .45, last = Math.min(this.n, start + Math.round(ring * 1.6 * SR));
    const voices = ins.unison ? [-ins.unison, ins.unison] : [0];
    for (const [ratio, amp, damp] of ins.partials) for (const cents of voices) {
      const w = TAU * f * ratio * 2 ** (cents / 1200) / SR; if (w * SR / TAU > 9000) continue;
      const a = level * amp / voices.length * (ratio > 1.5 ? .55 + level : 1), k = 6.9 * damp / (ring * SR), phase = this.random() * .6;
      const rise = ins.attack * SR;
      for (let i = Math.max(0, start); i < last; i++) {
        const j = i - start, on = j < rise ? .5 - .5 * Math.cos(Math.PI * j / rise) : 1;
        this.mix(i, a * on * Math.exp(-k * j) * Math.sin(w * j + phase), pan, ins.send);
      }
    }
    // the felt or the fingertip touching the instrument
    let lp = 0, lp2 = 0; const len = .035 * SR;
    for (let j = 0; j < len && start + j < this.n; j++) {
      lp += .09 * ((this.random() * 2 - 1) - lp); lp2 += .09 * (lp - lp2);
      if (start + j >= 0) this.mix(start + j, lp2 * level * ins.knock * 9 * Math.sin(Math.PI * j / len), pan, .2);
    }
  }
  chord(name, t, notes, level, spread = .022) { notes.forEach((n, i) => this.play(name, t + i * spread, n, level * (1 - i * .05), (i / Math.max(1, notes.length - 1) - .5) * .5)); }
  run(name, t, step, notes, from, to = from) { notes.forEach((n, i) => { const u = i / Math.max(1, notes.length - 1); this.play(name, t + i * step, n, from + (to - from) * u, (u - .5) * .6); }); }
  at(name, times, notes, from, to = from) { times.forEach((t, i) => { const u = i / Math.max(1, times.length - 1); this.play(name, t, notes[i], from + (to - from) * u, i % 2 ? .22 : -.22); }); }
  // Bowed strings: several slightly different players per note, swelling in and out
  pad(from, to, notes, level, swell, release) {
    notes.forEach((note, k) => { for (let v = 0; v < 4; v++) {
      const f = hz(midi(note)) * 2 ** ((v - 1.5) * 3.2 / 1200), rate = 4.3 + this.random() * .9, drift = this.random() * TAU, pan = (v - 1.5) * .45;
      for (let n = 1; n <= 6; n++) {
        const amp = PAD * level / 4 / n ** 1.6 * (1 - k * .06), offset = this.random() * TAU; let phase = offset;
        const b = Math.min(this.n, Math.round(to * SR));
        for (let i = Math.max(0, Math.round(from * SR)); i < b; i++) {
          const t = i / SR, up = Math.min(1, (t - from) / swell), down = Math.min(1, (to - t) / release);
          phase += TAU * f * n * (1 + .0016 * Math.sin(TAU * rate * t + drift)) / SR;
          this.mix(i, amp * Math.sin(up * Math.PI / 2) ** 2 * Math.sin(down * Math.PI / 2) ** 2 * Math.sin(phase), pan, .5);
        }
      }
    } });
  }
  // A small wooden room: eight feedback delays that lose their highs first
  room(seconds = 1.7) {
    const len = [1423, 1657, 1877, 2137, 2377, 2617, 2903, 3187], lines = len.map(n => new Float64Array(n)), at = len.map(() => 0), low = len.map(() => 0);
    const gain = len.map(n => 10 ** (-3 * n / (seconds * SR))), pre = Math.round(.016 * SR); let hl = 0, hr = 0;
    for (let i = pre; i < this.n; i++) {
      hl += .02 * (this.sl[i - pre] - hl); hr += .02 * (this.sr[i - pre] - hr);
      const inL = this.sl[i - pre] - hl, inR = this.sr[i - pre] - hr, y = lines.map((b, k) => low[k] += .38 * (b[at[k]] - low[k]));
      const sum = y.reduce((a, b) => a + b, 0) / 4; let l = 0, r = 0;
      for (let k = 0; k < 8; k++) {
        lines[k][at[k]] = (k % 2 ? inR : inL) * .5 + (y[k] - sum) * gain[k]; at[k] = (at[k] + 1) % len[k];
        if (k % 2) r += y[k] * (k % 4 === 1 ? 1 : -1); else l += y[k] * (k % 4 ? -1 : 1);
      }
      this.l[i] += l * .55; this.r[i] += r * .55;
    }
  }
  wav(gain) {
    const b = Buffer.alloc(44 + this.n * 4); b.write('RIFF'); b.writeUInt32LE(36 + this.n * 4, 4); b.write('WAVEfmt ', 8); b.writeUInt32LE(16, 16); b.writeUInt16LE(1, 20); b.writeUInt16LE(2, 22);
    b.writeUInt32LE(SR, 24); b.writeUInt32LE(SR * 4, 28); b.writeUInt16LE(4, 32); b.writeUInt16LE(16, 34); b.write('data', 36); b.writeUInt32LE(this.n * 4, 40);
    const end = Math.min(.5 * SR, this.n / 2);
    for (let i = 0; i < this.n; i++) {
      const left = this.n - i, fade = left < end ? .5 - .5 * Math.cos(Math.PI * left / end) : 1;
      [this.l[i], this.r[i]].forEach((v, c) => b.writeInt16LE(Math.round(32767 * Math.max(-1, Math.min(1, v * gain * fade))), 44 + i * 4 + c * 2));
    }
    return b;
  }
}

export const PIECES = {
  // Ticking a habit, just before its fox appears: one note that sits well in every fox's key, gone before the music starts.
  // The app plays it from res/raw/task_check.wav.
  tick: { seconds: .5, peak: -12, write(p) { p.play('marimba', .006, 'D5', .3); p.play('harp', .01, 'D5', .06); } },
  // D major. The reps are .348 s apart, and the lift, the wink and everything between sit on that beat.
  gym: { seconds: 5.783, write(p) {
    p.pad(0, 1.95, ['D3', 'A3', 'F#4'], .10, .7, .8);
    p.play('bass', .526, 'D2', .42); p.chord('marimba', .526, ['D4', 'A4'], .2);                             // catches the dumbbells
    p.run('kalimba', .90, .13, ['A4', 'D5', 'F#5'], .2, .24);                                               // the headline
    p.play('bass', 1.013, 'G2', .34); p.run('marimba', 1.03, .116, ['B3', 'D4', 'G4'], .15, .2);            // one
    p.play('bass', 1.361, 'A2', .34); p.run('marimba', 1.378, .116, ['C#4', 'E4', 'A4'], .16, .21);         // two
    p.play('kalimba', 1.66, 'A5', .1, .3);                                                                  // the streak ticks up
    p.pad(1.7, 3.0, ['A2', 'E3', 'G3', 'D4'], .17, 1.05, .22);                                              // the big one: held, and held
    p.run('marimba', 1.796, .1218, ['A3', 'B3', 'D4', 'E4', 'G4', 'A4', 'B4', 'C#5'], .07, .2);
    p.play('bass', 2.77, 'D2', .46); p.chord('piano', 2.77, ['D3', 'A3', 'F#4', 'A4', 'D5'], .26); p.pad(2.7, 4.2, ['D3', 'A3', 'F#4'], .13, .15, 1.2);   // up!
    p.run('harp', 3.10, .058, ['D5', 'F#5', 'A5', 'D6'], .11, .07);                                         // tosses them away
    p.play('marimba', 3.40, 'F#4', .13, -.3); p.play('marimba', 3.57, 'A4', .13, .3);                       // one arm, the other arm
    p.play('bass', 3.883, 'G2', .4); p.chord('piano', 3.883, ['G3', 'B3', 'F#4'], .2, .012);                // they land behind it
    p.pad(4.1, 5.78, ['D3', 'A3', 'E4', 'F#4'], .10, .5, .9);
    p.play('bass', 4.49, 'D2', .3); p.chord('piano', 4.49, ['D4', 'A4'], .16); p.run('kalimba', 4.49, .087, ['F#5', 'A5'], .15, .12);   // the wink
  } },
  // G major over a long bowed chord, with nothing sharper than a harp string.
  meditation: { seconds: 5.817, write(p) {
    p.pad(0, 3.75, ['G2', 'D3', 'A3', 'B3'], .17, 1.5, .75); p.pad(.9, 3.6, ['F#4'], .06, 1.4, .8);
    p.play('bowl', .40, 'D5', .15, -.2);                                                                    // palms together
    p.run('harp', .69, .15, ['G3', 'D4', 'A4', 'B4'], .17, .12);                                            // floats up, pebbles too
    p.run('kalimba', 1.42, .16, ['D5', 'G5', 'B5'], .14, .15);                                              // the headline
    p.play('harp', 1.98, 'A4', .1, .3);                                                                     // peeks
    p.play('kalimba', 2.14, 'D6', .055, .3); p.play('harp', 2.33, 'F#4', .09, .2);                          // the streak ticks up; eyes shut
    p.play('harp', 2.69, 'B4', .1, .3); p.play('harp', 2.85, 'D5', .085, .35);                              // peeks again
    p.play('piano', 3.27, 'C#5', .13);                                                                      // oh.
    p.run('harp', 3.545, .05, ['B5', 'A5', 'F#5', 'D5', 'B4', 'A4'], .06, .13);                             // drops
    p.play('bass', 3.849, 'G2', .42); p.chord('piano', 3.849, ['G3', 'D4', 'B4'], .2, .014);                // sits down, softly
    p.pad(4.0, 5.81, ['G2', 'D3', 'B3', 'F#4'], .13, .6, .9);
    p.run('harp', 4.36, .16, ['D4', 'G4'], .1); p.play('bowl', 4.72, 'G5', .11, .2); p.play('kalimba', 4.76, 'D6', .06, .25);   // as if nothing happened
  } },
  // F major. Each gulp is a step up the scale, the way a bottle rises in pitch as it fills.
  water: { seconds: 5.5, write(p) {
    p.pad(0, 2.3, ['F3', 'C4', 'A4'], .10, .8, .7);
    p.run('harp', .24, .09, ['A5', 'F5', 'C5'], .07, .11);                                                  // the glass drops in
    p.play('bass', .603, 'F2', .38); p.chord('marimba', .603, ['F4', 'C5'], .18);                           // caught
    p.run('kalimba', .96, .13, ['C5', 'F5', 'A5'], .19, .22);                                               // the headline
    [['F3', 'C4'], ['G3', 'D4'], ['A3', 'F4']].forEach(([a, b], i) => { p.play('bass', 1.23 + i * .278, a, .24); p.play('marimba', 1.30 + i * .278, b, .19, .2 - i * .2); });   // gulp, gulp, gulp
    p.play('kalimba', 1.68, 'C6', .08, .3);                                                                 // the streak ticks up
    p.play('bass', 2.099, 'A#2', .34); p.chord('piano', 2.099, ['D4', 'F4', 'A4'], .2, .03); p.pad(2.0, 3.9, ['A#2', 'F3', 'D4'], .11, .3, .9);   // aah
    p.run('harp', 2.951, .062, ['F4', 'A4', 'C5', 'F5'], .12, .07);                                         // tosses the glass away
    p.play('marimba', 3.334, 'C4', .18, -.25); p.play('marimba', 3.508, 'F4', .18, .25);                    // pats the belly
    p.play('bass', 3.977, 'C2', .32); p.chord('piano', 3.977, ['E3', 'A#3'], .17, .015);                    // pardon
    p.run('kalimba', 4.14, .13, ['E5', 'G5', 'A#5'], .07, .09);                                             // the bubbles rise
    p.play('kalimba', 4.569, 'C6', .13, -.3); p.play('bass', 4.60, 'F2', .3); p.chord('piano', 4.60, ['F3', 'C4', 'A4'], .19); p.pad(4.5, 5.5, ['F3', 'C4', 'A4'], .10, .3, .7);   // pop, and home
  } },
  // C major. The pages turn faster and faster up the harp, stop on an unfinished chord, then the ending lands.
  reading: { seconds: 5.8, write(p) {
    p.pad(0, 1.7, ['C3', 'G3', 'E4'], .10, .6, .7);
    p.run('harp', .08, .1, ['G5', 'E5', 'D5', 'C5', 'A4'], .06, .11);                                       // the pages float down
    p.play('bass', .683, 'C2', .36); p.chord('piano', .683, ['E4', 'G4'], .17);                             // the book
    p.play('kalimba', .996, 'B4', .09, -.3);                                                                // the glasses
    p.run('kalimba', 1.12, .14, ['G4', 'C5', 'E5'], .19, .22);                                              // the headline
    p.pad(1.5, 3.35, ['A2', 'E3', 'G3', 'C4'], .12, 1.2, .35);
    p.at('harp', [1.52, 1.778, 2.039, 2.213, 2.352, 2.465, 2.573, 2.681, 2.789], ['A3', 'C4', 'E4', 'G4', 'A4', 'B4', 'C5', 'D5', 'E5'], .13, .17);   // one page after another
    p.play('kalimba', 1.83, 'G5', .07, .35);                                                                // the streak ticks up
    p.play('bass', 2.987, 'G2', .28); p.chord('piano', 2.987, ['F4', 'B4'], .14, .012);                     // wait...
    p.play('bass', 3.352, 'C2', .44); p.chord('piano', 3.352, ['C3', 'G3', 'E4', 'B4', 'D5'], .24); p.pad(3.3, 4.9, ['C3', 'G3', 'E4'], .13, .15, 1.2);   // no way!
    p.run('harp', 3.46, .062, ['G5', 'C6', 'E6', 'D6', 'B5', 'G5'], .09, .05);                              // the pages fly off
    p.play('marimba', 4.204, 'D4', .15, -.2); p.play('marimba', 4.32, 'G4', .13, -.1);                      // straightens the glasses
    p.play('bass', 4.62, 'C2', .28); p.chord('piano', 4.62, ['E3', 'C4', 'G4'], .17); p.run('kalimba', 4.72, .1, ['E5', 'C6'], .13, .1); p.pad(4.4, 5.8, ['C3', 'G3', 'E4'], .10, .5, .9);   // the glint and the wink
  } },
  // A major. Every marimba note is a footstep: they speed up, tire, and slow down again.
  running: { seconds: 5.7, write(p) {
    const steps = [.5, .717, .85, .983, 1.117, 1.25, 1.367, 1.5, 1.617, 1.733, 1.85, 1.967, 2.083, 2.2, 2.333, 2.483, 2.65, 2.867];
    p.pad(0, 1.9, ['A2', 'E3', 'C#4'], .10, .7, .7); p.pad(1.4, 3.15, ['F#2', 'D3', 'A3'], .12, .7, .5);
    p.run('harp', .20, .075, ['A4', 'C#5', 'E5'], .08, .1);                                                 // ready
    p.at('marimba', steps, ['A3', 'E4', 'C#4', 'E4', 'A3', 'E4', 'C#4', 'E4', 'F#3', 'D4', 'A3', 'D4', 'F#3', 'D4', 'C#4', 'B3', 'A3', 'E3'], .13, .17);
    [[.5, 'A2'], [.983, 'E2'], [1.5, 'A2'], [1.967, 'D2'], [2.483, 'F#2']].forEach(([t, n]) => p.play('bass', t, n, .3));
    p.run('kalimba', .94, .15, ['E5', 'A5', 'C#6'], .16, .17);                                              // the headline
    p.play('kalimba', 1.65, 'E6', .055, .3);                                                                // the streak ticks up
    p.play('bass', 3.143, 'D2', .42); p.chord('piano', 3.143, ['D3', 'A3', 'C#4', 'F#4'], .2, .03); p.pad(3.1, 4.75, ['D3', 'A3', 'F#4'], .11, .3, .8);   // flat on the floor
    p.play('harp', 3.86, 'C#5', .1, -.3); p.play('marimba', 4.204, 'A3', .15, -.3);                         // a paw goes up; a paw goes down
    p.run('harp', 4.613, .062, ['E4', 'A4', 'C#5', 'E5'], .1, .13);                                         // and up again
    p.play('bass', 4.87, 'A2', .32); p.chord('piano', 4.87, ['A3', 'E4', 'C#5'], .18); p.play('kalimba', 5.0, 'A5', .1, .2); p.pad(4.7, 5.7, ['A2', 'E3', 'C#4'], .10, .3, .7);
  } },
  // E flat major, a lullaby on a music box.
  sleep: { seconds: 5.817, write(p) {
    p.pad(0, 2.0, ['D#3', 'A#3', 'G4'], .11, .9, .8);
    p.run('harp', .16, .12, ['G5', 'F5', 'D#5'], .07, .1); p.play('bass', .717, 'D#2', .28); p.play('marimba', .717, 'A#3', .13);   // the nightcap
    p.run('kalimba', 1.05, .16, ['A#4', 'D#5', 'G5'], .16, .17);                                            // the headline
    p.pad(1.0, 2.75, ['G#2', 'D#3', 'C4'], .13, .8, .8);                                                    // a yawn, and the night comes up
    p.play('bass', 1.587, 'G#2', .26); p.play('kalimba', 1.76, 'A#5', .055, .3);                            // the pillow; the streak ticks up
    p.play('harp', 1.90, 'G4', .1, .1); p.play('harp', 2.05, 'F4', .085, .05); p.play('kalimba', 2.213, 'C5', .09, -.2);   // nods off, starts up
    p.run('harp', 2.50, .08, ['A#4', 'G4', 'F4'], .08, .1);
    p.play('bass', 2.77, 'D#2', .36); p.chord('piano', 2.77, ['D#3', 'A#3', 'D4'], .15, .03); p.pad(2.6, 4.5, ['D#3', 'A#3', 'G4'], .12, .6, .5);   // asleep
    p.at('kalimba', [2.95, 3.27, 3.59, 3.91], ['G5', 'D#5', 'F5', 'A#4'], .13, .1);
    p.play('kalimba', 4.248, 'D6', .1, -.3);                                                                // the bubble pops
    p.run('harp', 4.42, .062, ['A#4', 'D#5', 'F5', 'G5'], .1, .13);                                         // awake!
    p.play('bass', 4.74, 'D#2', .34); p.chord('piano', 4.74, ['D#3', 'A#3', 'G4', 'D#5'], .19); p.play('kalimba', 4.95, 'A#5', .11, .2); p.pad(4.6, 5.81, ['D#3', 'A#3', 'G4'], .11, .3, .8);
  } },
  // E major. The marimba plays exactly the keys that are pressed.
  study: { seconds: 5.8, write(p) {
    const keys = [.98, 1.25, 1.45, 1.583, 1.7, 1.783, 1.867, 1.95, 2.083, 2.167, 2.3, 2.367, 2.483, 2.55, 2.667, 2.733, 2.833];
    p.pad(0, 1.9, ['E3', 'B3', 'G#4'], .10, .7, .7);
    p.run('harp', .10, .075, ['B5', 'G#5', 'E5'], .06, .1); p.play('bass', .335, 'E2', .36); p.chord('marimba', .335, ['E4', 'B4'], .16);   // the keyboard lands
    p.play('marimba', .561, 'G#4', .09, -.3); p.play('marimba', .66, 'B4', .09, .3);                        // stretches the fingers
    p.run('kalimba', 1.06, .15, ['B4', 'E5', 'G#5'], .19, .21);                                             // the headline
    p.at('marimba', keys, ['E4', 'F#4', 'G#4', 'B4', 'E4', 'F#4', 'G#4', 'B4', 'F#4', 'A4', 'B4', 'C#5', 'A4', 'B4', 'C#5', 'E5', 'F#5'], .09, .16);
    p.play('kalimba', 1.77, 'B5', .07, .3);                                                                 // the streak ticks up
    p.play('bass', 1.987, 'A2', .26); p.pad(1.8, 3.25, ['B2', 'F#3', 'A3', 'E4'], .16, 1.1, .2);            // faster, faster
    p.play('bass', 3.204, 'E2', .44); p.chord('piano', 3.204, ['A2', 'E3', 'C#4', 'G#4'], .23, .018); p.pad(3.15, 4.7, ['A2', 'E3', 'C#4'], .12, .15, 1.0);   // enter
    p.run('harp', 3.36, .1, ['E5', 'C#5', 'B4'], .07, .06);                                                 // the last keys land
    p.run('harp', 3.98, .12, ['G#5', 'F#5', 'E5', 'B4'], .09, .07);                                         // blows the smoke away
    p.play('bass', 4.62, 'E2', .28); p.chord('piano', 4.62, ['E3', 'B3', 'G#4'], .17); p.run('kalimba', 4.80, .1, ['F#5', 'B5'], .14, .12); p.pad(4.4, 5.8, ['E3', 'B3', 'G#4'], .10, .5, .9);   // smug
  } },
  // C major, 138 beats a minute: the fox's own tempo. A small acoustic band, no drums.
  dance: { seconds: 5.7, write(p) {
    const beat = b => b * .43478 - .1;
    p.pad(0, 2.6, ['C3', 'G3', 'E4'], .08, .6, .8);
    [[1, 'C2'], [2, 'G2'], [3, 'A2'], [4, 'E2'], [5, 'F2'], [5.5, 'G2']].forEach(([b, n]) => p.play('bass', beat(b), n, .36));
    [[1.5, ['E4', 'G4']], [2.5, ['E4', 'G4']], [3.5, ['C4', 'E4']], [4.5, ['B3', 'E4']], [5.5, ['C4', 'F4']]].forEach(([b, n]) => p.chord('marimba', beat(b), n, .15, .006));
    p.at('kalimba', [1, 1.5, 2].map(beat), ['E5', 'D5', 'C5'], .13, .12);
    p.at('kalimba', [2.5, 3, 3.5].map(beat), ['G4', 'C5', 'E5'], .19, .22);                                 // the headline
    p.at('kalimba', [4, 4.5, 5, 5.5].map(beat), ['G5', 'E5', 'D5', 'E5'], .13, .11);
    p.pad(2.3, 3.45, ['G2', 'D3', 'F3', 'B3'], .15, .9, .15);                                               // winds up
    p.run('harp', 2.839, .06, ['G4', 'A4', 'B4', 'D5', 'E5', 'G5', 'A5', 'B5'], .08, .13);                  // the spin
    p.play('bass', 3.378, 'C2', .44); p.chord('piano', 3.378, ['C3', 'G3', 'E4', 'G4', 'C5'], .25); p.pad(3.3, 4.4, ['C3', 'G3', 'E4'], .12, .12, .7);
    p.at('kalimba', [3.47, 3.6, 3.7, 3.88, 4.0, 4.12], ['E6', 'C6', 'G5', 'D6', 'A5', 'C6'], .07, .05);     // confetti
    p.play('bass', beat(9), 'F2', .34); p.chord('marimba', beat(9), ['F4', 'A4', 'C5'], .16, .012);
    p.play('bass', beat(10), 'C2', .4); p.chord('piano', beat(10), ['C3', 'G3', 'E4', 'C5'], .23); p.pad(4.2, 5.7, ['C3', 'G3', 'E4'], .11, .2, 1.1);   // the pose
    p.run('kalimba', beat(10.5), .1087, ['G5', 'C6'], .13, .11); p.at('kalimba', [4.93, 5.12], ['E6', 'D6'], .04, .035);
  } },
};

export function writeWav(name, file) {
  const piece = new Piece(PIECES[name].seconds); PIECES[name].write(piece); piece.room();
  let peak = 0; for (let i = 0; i < piece.n; i++) peak = Math.max(peak, Math.abs(piece.l[i]), Math.abs(piece.r[i]));
  if (PIECES[name].peak) { fs.writeFileSync(file, piece.wav(10 ** (PIECES[name].peak / 20) / peak)); return file; }   // too short to measure its loudness
  fs.writeFileSync(file, piece.wav(.5 / peak));
  const log = spawnSync('ffmpeg', ['-hide_banner', '-i', file, '-af', 'ebur128', '-f', 'null', '-'], { encoding: 'utf8' }).stderr;
  const loudness = +log.slice(log.lastIndexOf('Integrated')).match(/I:\s+(-?[\d.]+) LUFS/)[1];
  const gain = Math.min(.5 * 10 ** ((LOUDNESS - loudness) / 20), 10 ** (PEAK / 20));
  fs.writeFileSync(file, piece.wav(gain / peak));
  return file;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const [folder, ...names] = process.argv.slice(2);
  if (!folder) throw new Error('Usage: node fox-music.mjs <folder> [names]');
  fs.mkdirSync(folder, { recursive: true });
  for (const name of names.length ? names : Object.keys(PIECES)) console.log(writeWav(name, path.join(folder, `${name}.wav`)));
}
