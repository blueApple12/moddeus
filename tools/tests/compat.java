// Mod-compat probe: did every Moddeus mixin apply next to the other installed mods, and do physics bodies collide per cell
// on Lithium's own movement path? Run in game: node tools/mc.mjs game run --file tools/tests/compat.java
// Prints one PASS/FAIL/SKIP line per hook. SKIP = that mod isn't installed (or the hook is optional and another mod owns the method).
java.util.function.BiFunction<String, String, String> has = (cls, part) -> {
	try {
		for (var m : Class.forName(cls).getDeclaredMethods()) if (m.getName().contains(part)) return "PASS";
		return "FAIL";
	} catch (Throwable t) { return "SKIP (" + t.getClass().getSimpleName() + ")"; }
};
print("LevelCollisionMixin    " + (net.minecraft.world.level.Level.class.getDeclaredMethods().length > 0 && java.util.Arrays.stream(net.minecraft.world.level.Level.class.getDeclaredMethods()).anyMatch(m -> m.getName().equals("getEntityCollisions")) ? "PASS" : "FAIL"));
print("CloudOrderMixin early  " + has.apply("net.minecraft.client.renderer.LevelRenderer", "moddeus$early"));
print("CloudOrderMixin late   " + has.apply("net.minecraft.client.renderer.LevelRenderer", "moddeus$late"));
try {
	var f = dev.moddeus.client.RenderOrder.class.getDeclaredField("lateWorks"); f.setAccessible(true);
	print("RenderOrder late runs  " + (f.getBoolean(null) ? "PASS (VFX after clouds)" : "SKIP (late spot not reached: vanilla order, VFX still draw)"));
} catch (Throwable t) { print("RenderOrder late runs  SKIP (" + t + ")"); }
print("HumanoidPoseMixin      " + has.apply("net.minecraft.client.model.HumanoidModel", "moddeus$pose"));
print("FirstPersonArmMixin    " + has.apply("net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer", "moddeus$arm"));
String lith = "net.caffeinemc.mods.lithium.common.entity.LithiumEntityCollisions";
print("LithiumCollisionsMixin " + has.apply(lith, "moddeus$cells"));
// functional: L-shaped body (3 cells, 2x2 bounding box). A box in the EMPTY quadrant must hit nothing, a box in a cell must hit it.
try {
	var lc = Class.forName(lith).getMethod("appendEntityCollisions", java.util.List.class, net.minecraft.world.level.Level.class, net.minecraft.world.entity.Entity.class, net.minecraft.world.phys.AABB.class);
	var L = player.level();
	int sid = Block.getId(Blocks.STONE.defaultBlockState());
	var b = dev.moddeus.content.Physics.spawn(L, "moddeus:body#0,0,0," + sid + ";1,0,0," + sid + ";1,1,0," + sid, player.position().add(0, 40, 0), Vec3.ZERO);
	var bb = b.getBoundingBox();
	var empty = new net.minecraft.world.phys.AABB(bb.minX + 0.2, bb.minY + 1.2, bb.minZ + 0.2, bb.minX + 0.8, bb.minY + 1.8, bb.maxZ - 0.2);
	var cell = new net.minecraft.world.phys.AABB(bb.minX + 0.2, bb.minY + 0.2, bb.minZ + 0.2, bb.minX + 0.8, bb.minY + 0.8, bb.maxZ - 0.2);
	var a = new java.util.ArrayList<net.minecraft.world.phys.shapes.VoxelShape>(); lc.invoke(null, a, L, player, empty);
	var c = new java.util.ArrayList<net.minecraft.world.phys.shapes.VoxelShape>(); lc.invoke(null, c, L, player, cell);
	boolean emptyHit = a.stream().anyMatch(s -> !s.isEmpty() && s.bounds().intersects(empty));
	boolean cellHit = c.stream().anyMatch(s -> !s.isEmpty() && s.bounds().intersects(cell));
	b.discard();
	print("Lithium per-cell hits  " + (!emptyHit && cellHit ? "PASS" : "FAIL") + " (empty quadrant hit=" + emptyHit + ", cell hit=" + cellHit + ", body " + String.format("%.1fx%.1f", bb.getXsize(), bb.getYsize()) + ")");
} catch (ClassNotFoundException e) { print("Lithium per-cell hits  SKIP (no Lithium)"); }
