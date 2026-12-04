// Physics save check (run: node tools/mc.mjs game run --file tools/tests/physics-save.java) -> every line PASS.
// Bodies are saved with global block-state ids; ids move when blocks register in another order (restart, new mod block,
// other mods). content/PhysicsSave stores a by-name palette and remaps on load, so a saved body keeps its own blocks.
import dev.moddeus.content.PhysicsSave;
int log = Block.getId(Blocks.OAK_LOG.defaultBlockState()), dia = Block.getId(Blocks.DIAMOND_BLOCK.defaultBlockState()), glass = Block.getId(Blocks.GLASS.defaultBlockState());
String spec = "moddeus:body#0,0,0," + log + ";1,0,0," + dia + ";0,1,0,-1";
String pal = PhysicsSave.palette(spec);
print((pal.contains("minecraft:oak_log") && pal.contains("minecraft:diamond_block") ? "PASS" : "FAIL") + " palette names: " + pal);
print((PhysicsSave.remap(spec, pal).equals(spec) ? "PASS" : "FAIL") + " same session: spec unchanged");
// a world saved where oak_log had id 7 and diamond_block id 8 (other registration order)
String old = "moddeus:body#0,0,0,7;1,0,0,8;0,1,0,-1";
String now = PhysicsSave.remap(old, "7=minecraft:oak_log[axis=y]|8=minecraft:diamond_block");
print((now.equals("moddeus:body#0,0,0," + log + ";1,0,0," + dia + ";0,1,0,-1") ? "PASS" : "FAIL") + " shifted ids remapped: " + now);
print((PhysicsSave.remap("moddeus:debris#12", "12=minecraft:glass").equals("moddeus:debris#" + glass) ? "PASS" : "FAIL") + " single-block spec remapped");
print((PhysicsSave.remap("moddeus:body#0,0,0,5", "5=nosuchmod:gone").equals("moddeus:body#0,0,0,-1") ? "PASS" : "FAIL") + " removed block -> empty cell, no wrong block");
print((PhysicsSave.remap(old, "").equals(old) ? "PASS" : "FAIL") + " old save without palette untouched");
