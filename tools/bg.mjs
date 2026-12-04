// Background game for agents: a hidden, muted second Minecraft client to check things in. Never a window the player
// sees, never the player's world or Claude chats (an agent popped a game window up mid-game once, 2026-12-04).
// Gradle run "bg" (build.gradle): game dir run-bg/, -Dmoddeus.bg=true (client/game/BgMode: window born hidden, no bridge,
// quits after 15 idle min). While it runs it owns run/moddeus/game.json, so `mc game ...`, `mc test`, `mc build` reach it.
//   node tools/mc.mjs bg start    temp world "bg" = the dev world's level.dat + data (terrain regenerates), its datapacks
//                                 linked live; waits until a player is in the world (~1-2 min)
//   node tools/mc.mjs bg stop     quit it (play.bat runs this first: one dev client at a time, same build dir)
//   node tools/mc.mjs bg status
import fs from 'node:fs';
import path from 'node:path';
import { spawn, execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const BG = path.join(ROOT, 'run-bg'), WORLD = path.join(BG, 'saves', 'bg'), WIN = process.platform === 'win32';
const sleep = ms => new Promise(r => setTimeout(r, ms));
const die = m => { console.error('bg: ' + m); process.exit(1); };

function info() { try { return JSON.parse(fs.readFileSync(path.join(ROOT, 'run/moddeus/game.json'), 'utf8')); } catch { return null; } }
async function call(ep, i) {
  try { return await (await fetch(`http://127.0.0.1:${i.port}/${ep}?t=${i.token}`, { method: 'POST', body: '{}', signal: AbortSignal.timeout(4000) })).json(); }
  catch { return null; }
}
/** The game answering game.json (+ ready: a player in a world), or null. */
async function live() { const i = info(); const c = i && await call('context', i); return c ? { ...i, ready: !c.error } : null; }

/** Only ever kill a java process (a stale game.json pid may belong to something else by now). */
function javaPid(pid) {
  pid = Number(pid);
  if (!pid) return 0;
  try {
    const out = WIN ? execFileSync('tasklist', ['/FI', `PID eq ${pid}`, '/FO', 'CSV', '/NH'], { encoding: 'utf8', windowsHide: true })
      : execFileSync('ps', ['-p', String(pid), '-o', 'comm='], { encoding: 'utf8' });
    return /java/i.test(out) ? pid : 0;
  } catch { return 0; }
}

/** Links (junctions on Windows) are removed as links: deleting the temp world must never reach the dev world's files. */
function unlinkLink(p) { try { if (fs.lstatSync(p).isSymbolicLink()) fs.unlinkSync(p); } catch {} }
function link(target, at) { unlinkLink(at); if (fs.existsSync(target) && !fs.existsSync(at)) fs.symlinkSync(target, at, 'junction'); }

// Never paused (the hidden window never has focus), silent, light.
const FORCE = { fullscreen: 'false', pauseOnLostFocus: 'false', soundCategory_master: '0.0', narrator: '0', maxFps: '30',
  renderDistance: '8', simulationDistance: '8', onboardAccessibility: 'false' };
function options() {
  let lines = [];
  try { lines = fs.readFileSync(path.join(ROOT, 'run/options.txt'), 'utf8').split(/\r?\n/).filter(Boolean); } catch {}
  lines = lines.filter(l => !Object.hasOwn(FORCE, l.split(':')[0]));
  for (const [k, v] of Object.entries(FORCE)) lines.push(k + ':' + v);
  fs.writeFileSync(path.join(BG, 'options.txt'), lines.join('\n') + '\n');
}

function freshWorld() {
  const saves = path.join(ROOT, 'run/saves');
  const src = (fs.existsSync(saves) ? fs.readdirSync(saves) : []).map(d => path.join(saves, d))
    .filter(d => fs.existsSync(path.join(d, 'level.dat'))).sort((a, b) => fs.statSync(b).mtimeMs - fs.statSync(a).mtimeMs)[0];
  if (!src) die('no dev world in run/saves to base the temp world on');
  unlinkLink(path.join(WORLD, 'datapacks'));
  fs.rmSync(WORLD, { recursive: true, force: true });
  fs.mkdirSync(WORLD, { recursive: true });
  for (const e of fs.readdirSync(src, { withFileTypes: true })) {
    const from = path.join(src, e.name), to = path.join(WORLD, e.name);
    if (e.isFile() && e.name !== 'session.lock') fs.copyFileSync(from, to);
    // data/fabric = registry snapshot: a stale one stops on "Missing content detected" (Fabric writes a fresh one)
    else if (e.isDirectory() && e.name === 'data') fs.cpSync(from, to, { recursive: true, filter: f => !/[\\/]data[\\/]fabric([\\/]|$)/.test(f) });
  }
  link(path.join(src, 'datapacks'), path.join(WORLD, 'datapacks')); // mc tools write packs into the dev world: live here too
  return path.basename(src);
}

function launch() {
  const log = path.join(BG, 'launch.log');
  const env = { ...process.env, JAVA_HOME: path.join(ROOT, '.tools/jbr') };
  if (WIN) {
    // Start-Process -WindowStyle Hidden: gradle gets a hidden console of its own and outlives this process
    // (a spawn() child is killed with node's job; a detached cmd can pop up a console for its java child).
    const q = s => "'" + s.replace(/'/g, "''") + "'";
    execFileSync('powershell.exe', ['-NoProfile', '-NonInteractive', '-Command',
      `Start-Process -WindowStyle Hidden -FilePath ${q(path.join(ROOT, 'gradlew.bat'))} -ArgumentList 'runBg','--console=plain' ` +
      `-WorkingDirectory ${q(ROOT)} -RedirectStandardOutput ${q(log)} -RedirectStandardError ${q(log + '.err')}`],
      { env, windowsHide: true, stdio: 'ignore' });
  } else {
    const fd = fs.openSync(log, 'w');
    spawn(path.join(ROOT, 'gradlew'), ['runBg', '--console=plain'], { cwd: ROOT, env, detached: true, stdio: ['ignore', fd, fd] }).unref();
  }
  return log;
}

function visibleWindow(pid) {
  if (!WIN) return false;
  try { return execFileSync('powershell.exe', ['-NoProfile', '-Command', `(Get-Process -Id ${Number(pid)}).MainWindowHandle`], { encoding: 'utf8', windowsHide: true }).trim() !== '0'; }
  catch { return false; }
}

async function start() {
  const g = await live();
  if (g?.bg) return console.log('background game already running' + (g.ready ? '' : ' (loading)'));
  if (g) return console.log("the player's dev game is running: check in it without touching the player (mc game stage <ModId>, mc game studio ...)");
  await stop(true); // a wedged one
  fs.mkdirSync(BG, { recursive: true });
  options();
  link(path.join(ROOT, 'run/resourcepacks'), path.join(BG, 'resourcepacks'));
  const from = freshWorld();
  const log = launch(), t0 = Date.now();
  console.log(`starting hidden background game (temp world from "${from}")...`);
  for (;;) {
    await sleep(2000);
    const g = await live();
    if (g?.bg && g.ready) {
      if (visibleWindow(g.pid)) { await stop(true); die('its window was visible, so it was stopped (HiddenWindowMixin did not apply?)'); }
      return console.log(`background game ready in ${Math.round((Date.now() - t0) / 1000)}s: hidden, muted, temp world. ` +
        'mc game ... / mc test reach it. Stop: mc bg stop (quits itself after 15 idle min).');
    }
    const out = fs.existsSync(log) ? fs.readFileSync(log, 'utf8') : '';
    if (/BUILD FAILED|FAILURE:/.test(out) || Date.now() - t0 > 300_000)
      die('did not come up:\n' + out.split(/\r?\n/).slice(-25).join('\n') + '\n(full: ' + log + ', game log: run-bg/logs/latest.log)');
  }
}

async function stop(quiet) {
  const i = info();
  if (!i?.bg) { if (!quiet) console.log(i ? "the running game is the player's: left alone" : 'no background game'); return; }
  const pid = javaPid(i.pid);
  if (!pid) { if (!quiet) console.log('no background game running'); return; }
  await call('quit', i); // saves and exits
  for (let n = 0; n < 60 && javaPid(pid); n++) await sleep(500);
  if (javaPid(pid)) {
    if (WIN) try { execFileSync('taskkill', ['/PID', String(pid), '/T', '/F'], { windowsHide: true, stdio: 'ignore' }); } catch {}
    else try { process.kill(pid, 'SIGKILL'); } catch {}
  }
  if (!quiet) console.log('background game stopped');
}

async function status() {
  const g = await live();
  console.log(!g ? 'no game running' : g.bg ? `background game ${g.ready ? 'ready' : 'loading'} (pid ${g.pid})` : "the player's dev game is running (no background game)");
}

export async function run([sub = 'status', ...rest]) {
  if (sub === 'start') return start();
  if (sub === 'stop') return stop(rest.includes('--quiet'));
  if (sub === 'status') return status();
  die('usage: mc bg start|stop|status');
}
