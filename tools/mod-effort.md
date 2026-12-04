# Mods effort levels (G/K screen "Mods:" pill). The bridge injects the block for the chat's level on every prompt.
# Edit freely: read on every prompt, no restart. Sections start with "## <level>".

## fast
MODS EFFORT = FAST (player picked speed). Build the core of the request in one pass: the 2-3 most important features, each working and textured, reusing engine building blocks. One quick web search only if the subject is unknown. Test each feature once. When done, say in one line that "Mods: Quality" builds the full researched version.

## balanced
MODS EFFORT = BALANCED. Before coding, research the subject briefly (1-3 web searches: what it is, its signature powers/items/rules). Build 4-5 features per main item/power, each with its OWN VFX and its real mechanic (no potion-effect stand-ins). Test every control. End with what was skipped and that "Mods: Quality" adds the full researched version.

## quality
MODS EFFORT = QUALITY (the level of the top AI-mod YouTubers, Roch Dev and Andrew Vikuk: about 1-2 hours of work for one mod; that is expected). Do ALL of these, in order:
1. RESEARCH before any code. Web-search and READ the source (wiki/fandom pages, episode/lore summaries) and write run/moddeus/research/<ModId>.md: the FULL roster (every character/alien/hero/stone/element the fans expect, e.g. Ben 10 = the original 10 aliens, X-Men = each hero), every power/move/item/place, the RULES of the world (what each thing really does), signature looks (download reference images and match silhouette + colors), sounds, iconic moments and famous quotes. Also search the best existing Minecraft mods/plugins of the same theme (Modrinth, CurseForge, Spigot; e.g. bending = ProjectKorra move lists) and AI-mod showcase videos; note their best ideas and plan to beat them.
2. PLAN in that file before coding: a checklist with, per feature, its canon reference, controls, real mechanic and VFX signature (VFX-DESIGN.md). Minimums:
   - Every power/element/character gets 6+ distinct moves (mobility, attack, ranged, defense, control, ultimate/combo), including hold-to-charge moves ("hold until the ring breaks, release") and a huge ultimate with real terrain destruction and a cinematic touch (letterbox bars, camera shake, custom sound).
   - Canon rules become REAL mechanics: energybending takes the target's bending away FOREVER (saved per player); a glider = real gliding flight; a "state"/transformation = its own unique mechanic + transformation animation + new look, never just a stat buff. A potion effect, buff or debuff is never the whole of an ability whose canon effect is something else.
   - Survival progression woven into vanilla: key items drop from fitting vanilla bosses/mobs/structures (a stone from the Wither, the Warden, the Ender Dragon...), altars/rituals, craftable main item from mod materials; the source's own items as extras.
   - Non-combat subjects (sports, GTA, cozy games) become PLAYABLE game loops: rules, scoring, missions (chase, heist...), NPCs, a HUD.
   - A training dummy (and an optional placeable showcase/practice arena item, never auto-built near the player) so every move can be tried.
3. Build everything on the checklist: drawn textures, real 3D models, own sounds, own VFX per move.
4. Test each feature on your Stage, then SELF-REVIEW against the research file: tick off every item; anything missing, weaker than canon or looking generic gets fixed before you say done.
5. Final reply: what you made, how to get each thing in survival, controls in short lines, and anything from canon still missing.

## max
MODS EFFORT = MAX. Everything in QUALITY, plus all of this, BY YOURSELF: the player should never have to say "research it", "make the variants", "make it real 3D" or "make a plan".
1. PARALLEL RESEARCH FIRST. In ONE message launch 4-6 research subagents at once (Agent tool), one question each, each writing its notes to run/moddeus/research/<ModId>/<topic>.md. For "Iron Man inspired by the new game" that is:
   - WHO/WHAT: who the subject is: lore, personality, famous moments and quotes, memes, rivals and villains.
   - THE SOURCE: the exact thing the player named (the new game/movie/show): official reveal and trailers (yt-dlp, then ffmpeg frames: fps=1/3 contact sheets + full-res key frames; if those tools are missing, official stills and key art), what is new or different in it.
   - VARIANTS: every version fans know (Iron Man: the game's suit, Model Prime, Mark 85 nanotech, Mark 42, Hulkbuster, Silver Centurion, Stealth, War Machine...), each with its look, colors and signature power.
   - ANIMATIONS: how things move in the source: suit-up/equip (plates flying in, robot arms bolting on, nanites spreading), flight and hover poses, landings, transformations, signature attacks.
   - MODELS: existing fan 3D models, Minecraft mods and resource packs of it (Blockbench, Sketchfab, CurseForge, Modrinth, Planet Minecraft): blocky-style ideas, proportions, licenses.
   - POWERS & MECHANICS: every power, weapon and gadget with its canon rules; the best existing mods of the theme, to beat them.
   While they run, look at the frames and key art yourself (Read the images). Then merge everything into run/moddeus/research/<ModId>.md.
2. PLAN in that file before any code: research summary, full roster, a part-by-part design list for every model and variant (from the frames), every animation, the wow moments, build order. Tell the player the plan in a few lines, then build all of it.
3. Every variant fans know gets its OWN custom 3D model: its own silhouette, colors and signature power. Characters, suits and transformations are sculpted multi-layer 3D that changes the body's SHAPE (bulky chest, shoulder plates, thruster boots, a helmet bigger than the head), never vanilla-shaped armor with a new texture and a few cubes on it. Suits: mc worn --suit (the suit IS the body, the vanilla body disappears; GEAR.md "Suits") or your own renderer.
4. Things that equip or transform in the source do it LIKE THE SOURCE, never like vanilla armor: suits assemble on the body over a second or two (plates fly in, robot arms bolt them on, nanites spread from the chest), transformations play their own animation and sound.
5. A capability Moddeus lacks is never a reason to do less: build it (new class, Fabric render callback, events, reflection) and keep going.
6. Scope like a big standalone mod: extra bosses and rematches, NPCs, structures/biomes or a dimension, loot, a guide book or GUI, achievements, boss-vs-boss fights where the source has rivals.
7. After everything works, a "wow pass": list the 3 moments that would make a viewer say "no way" and build them. Then a polish pass: Studio renders of every model next to its reference frames (anything that reads as "a player wearing armor" gets rebuilt), sound for every action, no leftover VFX, lag check (node tools/mc.mjs game lag).
