// Draws the still foxes of the app (app/src/main/res/drawable-nodpi) from the same code as the fox clips.
//
//   fox_pose_*.webp   trimmed, for small places
//   fox_large_*.webp  for the onboarding: big enough for its size, and as wide on the left as on the right, where the
//                     tail is, so that a centred picture has the fox itself in the centre
//
//   node app-animations/render-poses.mjs [output folder]
//
// Needs Chrome or Edge (set BROWSER to override the location).
import http from 'node:http';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawn } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const OUT = process.argv[2] || path.join(HERE, '..', 'app', 'src', 'main', 'res', 'drawable-nodpi');
// name: the clip, its frame, and the height of the small picture
const POSES = {
  hello: ['water', 18, 520], drink: ['water', 93, 586], read: ['reading', 96, 542],
  run: ['running', 186, 604], calm: ['meditation', 120, 560], wink: ['dance', 30, 508],
};
const LARGE = 1040;

const BROWSER = process.env.BROWSER || [
  'C:/Program Files/Google/Chrome/Application/chrome.exe',
  'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
  '/usr/bin/google-chrome', '/usr/bin/chromium',
  '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
].find(p => fs.existsSync(p));
if (!BROWSER) throw new Error('No Chrome or Edge found; set BROWSER');

// runs in the page
async function shoot(Fox, poses, LARGE) {
  const AXIS = 552, LEFT = 300, TOP = 300, SIZE = 1700;       // the middle of the fox in its scene, and room around the scene
  const draw = (frame, k) => {
    const canvas = document.createElement('canvas'); canvas.width = canvas.height = Math.ceil(SIZE * k);
    const c = canvas.getContext('2d', { willReadFrequently: true }); c.setTransform(k, 0, 0, k, LEFT * k, TOP * k);
    Fox.on(c); Fox.draw(frame);
    const n = canvas.width, d = c.getImageData(0, 0, n, n).data; let x0 = n, x1 = 0, y0 = n, y1 = 0;
    for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) if (d[(y * n + x) * 4 + 3] > 8) { x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y); }
    return { canvas, x0, x1: x1 + 1, y0, y1: y1 + 1 };
  };
  for (const [name, [, frame, small]] of poses) {
    const one = draw(frame, 1);
    for (const [kind, height] of [['pose', small], ['large', LARGE]]) {
      const k = height / (one.y1 - one.y0), b = draw(frame, k), axis = (LEFT + AXIS) * k;
      if (kind === 'large') { const half = Math.max(axis - b.x0, b.x1 - axis); b.x0 = Math.floor(axis - half); b.x1 = Math.ceil(axis + half); }
      const out = document.createElement('canvas'); out.width = b.x1 - b.x0; out.height = b.y1 - b.y0;
      out.getContext('2d').drawImage(b.canvas, -b.x0, -b.y0);
      const blob = await new Promise(r => out.toBlob(r, 'image/webp', .92));
      await fetch(`/save/fox_${kind}_${name}`, { method: 'POST', body: blob });
    }
  }
}

const clips = [...new Set(Object.values(POSES).map(p => p[0]))];
function page(clip) {
  const html = fs.readFileSync(path.join(HERE, 'fox-animations', `fullscreen-${clip}.html`), 'utf8');
  const cut = html.indexOf('// ================ the full-screen moment that joins them');
  if (cut < 0) throw new Error(`${clip}: composition not found`);
  // only the fox: no shadow, dust or pebbles around it, and no drops of sweat that are about to vanish
  const fox = html.slice(0, cut).replace(/floor: 'rgba\([^)]*\)'/g, "floor: 'rgba(0,0,0,0)'")
    .replace('under(p); const sw', 'const sw').replace('ctx.restore(); over(p);', 'ctx.restore();')
    .replace('if (u < 0 || u > .6) continue;', 'if (u < 0 || u > .4) continue;')
    .replace(' dust(p.t - T.land, 1.1);', '').replace('ctx.fill(); puffs(p);', 'ctx.fill();');
  const poses = Object.entries(POSES).filter(([, p]) => p[0] === clip);
  return `${fox}\n;(${shoot})(Fox, ${JSON.stringify(poses)}, ${LARGE}).then(() => fetch('/done/${clip}', { method: 'POST' }),
    e => fetch('/fail/${clip}', { method: 'POST', body: String(e && e.stack || e) }));\n</script></body></html>`;
}

const ends = new Map();
const server = http.createServer(async (req, res) => {
  const [, what, name] = req.url.split('/');
  if (what === 'page' && clips.includes(name)) { res.writeHead(200, { 'content-type': 'text/html; charset=utf-8' }).end(page(name)); return; }
  const chunks = []; for await (const c of req) chunks.push(c); const body = Buffer.concat(chunks);
  if (what === 'save' && /^fox_(pose|large)_[a-z]+$/.test(name)) { fs.writeFileSync(path.join(OUT, `${name}.webp`), body); console.log(`${name}: ${(body.length / 1024).toFixed(0)} KB`); }
  if (what === 'done') ends.get(name).resolve();
  if (what === 'fail') ends.get(name).reject(new Error(`${name}: ${body}`));
  res.end();
});

server.listen(0, '127.0.0.1', async () => {
  try {
    await Promise.all(clips.map(clip => new Promise((resolve, reject) => {
      const profile = fs.mkdtempSync(path.join(os.tmpdir(), 'fox-poses-'));
      const browser = spawn(BROWSER, ['--headless=new', '--no-first-run', '--disable-extensions', `--user-data-dir=${profile}`,
        `http://127.0.0.1:${server.address().port}/page/${clip}`], { stdio: 'ignore' });
      const timer = setTimeout(() => ends.get(clip).reject(new Error(`${clip}: no answer`)), 50000);
      const end = then => value => {
        clearTimeout(timer); browser.kill(); then(value);
        setTimeout(() => { try { fs.rmSync(profile, { recursive: true, force: true }); } catch { /* the browser may still hold it */ } }, 1500);
      };
      ends.set(clip, { resolve: end(resolve), reject: end(reject) });
    })));
  } catch (e) { console.error(e.message); process.exitCode = 1; }
  server.close(); setTimeout(() => process.exit(), 2000);
});
