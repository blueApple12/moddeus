// Texture-swap check (run: node tools/mc.mjs game run --file tools/tests/atlas-models.java) -> "PASS ..." or "FAIL ...".
// Every baked block quad (what chunks AND physics bodies draw) must sit inside the live atlas spot of its own sprite.
// A quad baked against an older stitch draws whatever texture lives there now: the "texture swap".
var mcc = net.minecraft.client.Minecraft.getInstance();
var at = new net.minecraft.client.renderer.texture.TextureAtlas[1];
mcc.getAtlasManager().forEach((id, a) -> { if (a.location().equals(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS)) at[0] = a; });
var atlas = at[0];
var set = mcc.getModelManager().getBlockStateModelSet();
var rnd = net.minecraft.util.RandomSource.create(42);
int quads = 0, bad = 0;
java.util.List<String> worst = new java.util.ArrayList<>();
var dirs = new java.util.ArrayList<net.minecraft.core.Direction>(java.util.Arrays.asList(net.minecraft.core.Direction.values()));
dirs.add(null);
for (var b : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
	var st = b.defaultBlockState();
	var parts = new java.util.ArrayList<net.minecraft.client.renderer.block.dispatch.BlockStateModelPart>();
	set.get(st).collectParts(rnd, parts);
	for (var p : parts) for (var d : dirs) for (var q : p.getQuads(d)) {
		var s = q.materialInfo().sprite();
		if (!s.atlasLocation().equals(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS)) continue;
		var live = atlas.getSprite(s.contents().name());
		quads++;
		float e = 1e-4f;
		for (int i = 0; i < 4; i++) {
			long uv = q.packedUV(i);
			float u = net.minecraft.client.model.geom.builders.UVPair.unpackU(uv), v = net.minecraft.client.model.geom.builders.UVPair.unpackV(uv);
			if (u < live.getU0() - e || u > live.getU1() + e || v < live.getV0() - e || v > live.getV1() + e) {
				bad++;
				if (worst.size() < 5) worst.add(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b) + " " + s.contents().name());
				break;
			}
		}
	}
}
print((bad == 0 ? "PASS " : "FAIL ") + bad + "/" + quads + " block quads outside their sprite " + worst + " | stale sprites " + dev.moddeus.client.SpriteKeeper.stale());
