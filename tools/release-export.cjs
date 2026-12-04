// Copies the public (core-only) tree into a target dir: skips personal/IP mods, packs, unlicensed 3rd-party skills.
// Usage: node tools/release-export.cjs <project> <target>  (target = git worktree of branch "public", remote origin = github moddeus)
const fs=require('fs'),path=require('path'),cp=require('child_process');
const [SRC,DST]=process.argv.slice(2);
(async()=>{
const files=cp.execSync('git ls-files -co --exclude-standard',{cwd:SRC,encoding:'utf8',maxBuffer:64e6}).trim().split('\n');
// The player's own mods (every project in run/moddeus/projects.json: its Java, content JSON, assets/data, lang/sound keys)
// are theirs, never the public core. Name filters alone let 1444 files of Superpowers/NaturalDisasters through (0.2.2).
const {owned}=await import('./share.mjs');
let projects=[];try{projects=JSON.parse(fs.readFileSync(path.join(SRC,'run/moddeus/projects.json'),'utf8'))}catch{}
const mods=projects.map(p=>{try{return owned(SRC,p.id)}catch(e){console.error('owned',p.id,e.message);process.exit(1)}});
const modFiles=new Set(mods.flatMap(o=>o.disk.map(f=>path.relative(SRC,f).replace(/\\/g,'/'))));
const modKey=k=>mods.some(o=>o.key(k));
// + anything else named after a mod (stray SuperpowersX.java at the root, docs/superpowers/ design notes).
// docs/ and root-level .java are never core: once a mod is deleted its name leaves projects.json and its leftovers there leaked.
const NEVER_CORE=/^docs\/|^[^/]+\.java$/;
const modName=new RegExp('(^|/)('+projects.flatMap((p,i)=>[p.id,mods[i].ns]).filter(Boolean).join('|')+')','i');
const IP=/symbiote|infinity|gauntlet|venom|carnage|creative_?flight|thanos|spider|bugle/i;
const SKIP=f=>modFiles.has(f)||NEVER_CORE.test(f)||(projects.length&&modName.test(f))||IP.test(f)||/^packs\//.test(f)||/^\.agents\//.test(f)||/^\.claude\/skills\/(create-game-vfx|game-vfx|pixel-art)(\/|$)/.test(f)||f==='skills-lock.json';
const DOC=/\.(md|java|mjs)$/;
let n=0,skipped=0;
for(const f of files){if(SKIP(f)){skipped++;continue}const s=path.join(SRC,f);let st;try{st=fs.lstatSync(s)}catch{continue}if(!st.isFile())continue;const d=path.join(DST,f);fs.mkdirSync(path.dirname(d),{recursive:true});
 let buf=fs.readFileSync(s);
 if(DOC.test(f)){let t=buf.toString('utf8');
  if(f.endsWith('.md'))t=t.split('\n').filter(l=>!/symbiote|venom|carnage|spider-man|thanos/i.test(l)).join('\n');
  t=t.replace(/Infinity Gauntlet/g,'Storm Staff').replace(/InfinityGauntlet/g,'StormStaff').replace(/infinity:gauntlet/g,'storm:staff').replace(/infinity:infinity_gauntlet/g,'storm:storm_staff').replace(/infinity:/g,'storm:');buf=Buffer.from(t)}
 if(f==='src/main/resources/assets/moddeus/lang/en_us.json'){const j=JSON.parse(buf.toString());for(const k of Object.keys(j))if(IP.test(k)||IP.test(j[k])||modKey(k))delete j[k];buf=Buffer.from(JSON.stringify(j,null,2)+'\n')}
 if(f==='src/main/resources/assets/moddeus/sounds.json'){const j=JSON.parse(buf.toString());for(const k of Object.keys(j))if(IP.test(k)||IP.test(JSON.stringify(j[k]))||modKey(k))delete j[k];buf=Buffer.from(JSON.stringify(j,null,2)+'\n')}
 if(f==='src/main/resources/assets/moddeus_keys/lang/en_us.json')buf=Buffer.from('{}\n');
 fs.writeFileSync(d,buf);n++}
console.log('copied',n,'skipped',skipped,'(player mods:',projects.map(p=>p.id).join(', ')||'none',modFiles.size,'files)');
})();
