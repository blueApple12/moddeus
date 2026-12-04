// check: deleting a project that has the SAME name as another (Superpowers2 "Superpowers") must not take the other's files
// run: node <this> <project root>
import fs from 'node:fs'; import path from 'node:path'; import os from 'node:os';
const proj = process.argv[2];
const m = await import('file://' + path.join(proj, 'tools/share.mjs').replace(/\\/g, '/'));
const root = fs.mkdtempSync(path.join(os.tmpdir(), 'sharetest-'));
const w = (p, s) => { fs.mkdirSync(path.dirname(path.join(root, p)), { recursive: true }); fs.writeFileSync(path.join(root, p), s); };
w('run/moddeus/projects.json', JSON.stringify([{ id: 'Superpowers', name: 'Superpowers' }, { id: 'Superpowers2', name: 'Superpowers' }]));
w('src/main/resources/assets/superpowers/lang/en_us.json', '{}');
w('src/main/resources/moddeus/content/apex_core.json', JSON.stringify({ tab: 'Superpowers', namespace: 'superpowers' }));
w('src/main/java/dev/moddeus/content/SuperpowersApex.java', 'class X{}');
w('src/main/java/dev/moddeus/content/Superpowers2Thing.java', 'class Y{}');
let ok = true;
try {
  const o = m.owned(root, 'Superpowers2');
  const names = o.disk.map(f => path.basename(f));
  console.log('Superpowers2 would delete:', names);
  if (names.some(n => n === 'en_us.json' || n === 'apex_core.json' || n === 'SuperpowersApex.java')) { ok = false; console.log('FAIL: took the other mod\'s files'); }
  if (!names.includes('Superpowers2Thing.java')) { ok = false; console.log('FAIL: missed its own class'); }
} catch (e) { ok = false; console.log('ERR', e.message); }
fs.rmSync(root, { recursive: true, force: true });
console.log(ok ? 'PASS' : 'FAIL');
