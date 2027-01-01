// Renders the full-screen fox references into the clips the Android app plays (app/src/main/res/raw/fox_*.mp4).
//
// Only the fox scene is kept: the mock Today screen, the headline, the points and the streak are left out,
// because the app draws those itself with the user's real numbers. The sound is the music in fox-music.mjs.
//
//   node app-animations/render-app-clips.mjs [--sound-only] [water gym ...]
//
// --sound-only gives the existing clips new music and leaves their pictures as they are.
//
// Needs ffmpeg on the PATH and Chrome or Edge (set BROWSER to override the location).
import http from 'node:http';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawn, spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { writeWav } from './fox-music.mjs';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const SRC = path.join(HERE, 'fox-animations');
const OUT = path.join(HERE, '..', 'app', 'src', 'main', 'res', 'raw');
const ALL = ['water', 'gym', 'meditation', 'reading', 'running', 'sleep', 'study', 'dance'];
const W = 720, H = 1560, FPS = 60, PARALLEL = 4;
const TAIL = 0.4;                                   // the fox holds its last pose while the app shrinks the screen away

const BROWSER = process.env.BROWSER || [
  'C:/Program Files/Google/Chrome/Application/chrome.exe',
  'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
  '/usr/bin/google-chrome', '/usr/bin/chromium',
  '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
].find(p => fs.existsSync(p));

const soundOnly = process.argv.includes('--sound-only'), asked = process.argv.slice(2).filter(a => a !== '--sound-only');
if (!BROWSER && !soundOnly) throw new Error('No Chrome or Edge found; set BROWSER');
const names = asked.length ? asked : ALL;
for (const n of names) if (!ALL.includes(n)) throw new Error(`Unknown clip "${n}"; expected one of ${ALL.join(', ')}`);

const SOUND = ['-c:a', 'aac', '-b:a', '128k', '-movflags', '+faststart'];
const music = name => writeWav(name, path.join(os.tmpdir(), `fox_${name}_${process.pid}.wav`));

function replaceSound(name) {
  const target = path.join(OUT, `fox_${name}.mp4`), temp = path.join(os.tmpdir(), `fox_${name}_${process.pid}.mp4`), wav = music(name);
  const { status } = spawnSync('ffmpeg', ['-v', 'error', '-y', '-i', target, '-i', wav, '-map', '0:v', '-map', '1:a', '-c:v', 'copy', ...SOUND, temp], { stdio: 'inherit' });
  fs.rmSync(wav);
  if (status !== 0) throw new Error(`${name}: ffmpeg exited ${status}`);
  fs.copyFileSync(temp, target); fs.rmSync(temp);
  console.log(`${name}: new sound, ${(fs.statSync(target).size / 1024).toFixed(0)} KB`);
}

const once = (text, from, to, name) => {
  const parts = text.split(from);
  if (parts.length !== 2) throw new Error(`${name}: expected exactly one "${from}", found ${parts.length - 1}`);
  return parts.join(to);
};

function prepare(name) {
  let html = fs.readFileSync(path.join(SRC, `fullscreen-${name}.html`), 'utf8');
  const timing = html.match(/OPEN = ([\d.]+), FOX0 = [\d.]+, CLOSE = ([\d.]+)/);
  if (!timing) throw new Error(`${name}: timing line not found`);
  const open = +timing[1], close = +timing[2], frames = Math.round((close - open + TAIL) * FPS);
  // everything after this marker is the composition of the two scenes
  const mark = '// ================ the full-screen moment that joins them';
  const cut = html.indexOf(mark);
  if (cut < 0) throw new Error(`${name}: composition not found`);
  let head = html.slice(0, cut), tail = html.slice(cut);
  head = once(head, `CLOSE = ${timing[2]}`, 'CLOSE = 99', name);                 // the app closes the scene, not the clip
  tail = tail.replace(/const spread = t => [^\n]*/, 'const spread = t => 1;');
  tail = once(tail, "'#F8FAFC'", "'#6D247F'", name);
  tail = once(tail, 'Today.draw(f);', '', name);
  tail = once(tail, 'words(t); main.restore();', 'main.restore();', name);
  const feed = `<script>(async () => { try {
    const small = document.createElement('canvas'); small.width = ${W}; small.height = ${H};
    const c = small.getContext('2d', { willReadFrequently: true }); c.imageSmoothingQuality = 'high';
    const first = ${Math.round(open * FPS)};
    for (let i = 0; i < ${frames}; i++) {
      window.draw(Math.min(first + i, window.FRAMES - 1)); c.drawImage(document.getElementById('c'), 0, 0, ${W}, ${H});
      await fetch('/frame/${name}', { method: 'POST', body: c.getImageData(0, 0, ${W}, ${H}).data });
    }
    await fetch('/done/${name}', { method: 'POST' });
  } catch (e) { await fetch('/fail/${name}', { method: 'POST', body: String(e && e.stack || e) }); } })();</script>`;
  return { html: (head + tail).replace('</body>', feed + '</body>'), frames };
}

const jobs = new Map();
const server = http.createServer(async (req, res) => {
  const [, what, name] = new URL(req.url, 'http://x').pathname.split('/'), job = jobs.get(name);
  if (!job) { res.writeHead(404).end(); return; }
  if (what === 'page') { res.writeHead(200, { 'content-type': 'text/html' }).end(job.html); return; }
  const chunks = []; for await (const c of req) chunks.push(c); const body = Buffer.concat(chunks);
  if (what === 'frame') { if (!job.ff.stdin.write(body)) await new Promise(r => job.ff.stdin.once('drain', r)); job.got++; }
  if (what === 'done') job.ff.stdin.end();
  if (what === 'fail') { job.reject(new Error(`${name}: ${body}`)); job.ff.kill(); }
  res.end();
});

function render(name) {
  return new Promise((resolve, reject) => {
    const { html, frames } = prepare(name), seconds = frames / FPS;
    const target = path.join(OUT, `fox_${name}.mp4`), temp = path.join(os.tmpdir(), `fox_${name}_${process.pid}.mp4`);
    const wav = music(name);
    const profile = fs.mkdtempSync(path.join(os.tmpdir(), 'fox-render-'));
    const ff = spawn('ffmpeg', ['-v', 'error', '-y',
      '-f', 'rawvideo', '-pix_fmt', 'rgba', '-s', `${W}x${H}`, '-r', `${FPS}`, '-i', 'pipe:0',
      '-i', wav,
      '-map', '0:v', '-map', '1:a',
      // BT.601 and no B-frames: what every phone's decoder gets right, also those that ignore the colour tags
      '-vf', 'scale=out_color_matrix=bt601:out_range=tv,format=yuv420p',
      '-c:v', 'libx264', '-profile:v', 'main', '-preset', 'slow', '-crf', '25', '-tune', 'animation', '-bf', '0', '-refs', '1', '-g', '60',
      '-colorspace', 'smpte170m', '-color_primaries', 'smpte170m', '-color_trc', 'smpte170m', '-color_range', 'tv',
      ...SOUND, temp], { stdio: ['pipe', 'inherit', 'inherit'] });
    const browser = spawn(BROWSER, ['--headless=new', '--no-first-run', '--disable-extensions', '--disable-background-timer-throttling',
      `--user-data-dir=${profile}`, `http://127.0.0.1:${server.address().port}/page/${name}`], { stdio: 'ignore' });
    const job = { html, ff, got: 0, reject }; jobs.set(name, job);
    ff.stdin.on('error', () => {});
    ff.on('close', code => {
      browser.kill(); fs.rmSync(wav, { force: true });
      setTimeout(() => { try { fs.rmSync(profile, { recursive: true, force: true }); } catch { /* the browser may still hold it */ } }, 1500);
      if (code !== 0 || job.got !== frames) return reject(new Error(`${name}: ffmpeg exited ${code} after ${job.got}/${frames} frames`));
      fs.copyFileSync(temp, target); fs.rmSync(temp);
      console.log(`${name}: ${frames} frames, ${seconds.toFixed(2)} s, ${(fs.statSync(target).size / 1024).toFixed(0)} KB`);
      resolve();
    });
  });
}

if (soundOnly) for (const name of names) replaceSound(name);
else server.listen(0, '127.0.0.1', async () => {
  try {
    const queue = [...names];
    await Promise.all(Array.from({ length: Math.min(PARALLEL, queue.length) }, async () => { while (queue.length) await render(queue.shift()); }));
  } catch (e) { console.error(e.message); process.exitCode = 1; }
  server.close(); setTimeout(() => process.exit(), 2000);
});
