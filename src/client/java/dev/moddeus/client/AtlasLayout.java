package dev.moddeus.client;

import java.lang.reflect.Field;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * Did the blocks atlas move? Chunk meshes carry baked UVs, so any re-stitch that moves a sprite must rebuild them, or blocks
 * show other blocks' textures. LightReload used to guess from the changed paths: a reload for an item/model file still
 * re-stitched the atlas when another chat had just added a block texture, and that texture's own event then took the Pixels
 * fast path (sprite already there), so no rebuild ever came. Now the layout itself decides.
 */
public final class AtlasLayout {
	private AtlasLayout() {}

	static volatile long before;
	static Field byName;

	/** Before a reload. */
	public static void mark(Minecraft mc) { before = hash(mc); }

	/** After it: true when any blocks-atlas sprite was added, removed or moved. */
	public static boolean moved(Minecraft mc) { return hash(mc) != before; }

	static long hash(Minecraft mc) {
		try {
			if (byName == null) { Field f = TextureAtlas.class.getDeclaredField("texturesByName"); f.setAccessible(true); byName = f; }
			TextureAtlas[] at = new TextureAtlas[1];
			mc.getAtlasManager().forEach((id, a) -> { if (a.location().equals(TextureAtlas.LOCATION_BLOCKS)) at[0] = a; });
			if (at[0] == null) return 0;
			long h = 0;
			for (var e : ((Map<?, ?>) byName.get(at[0])).entrySet()) {
				TextureAtlasSprite s = (TextureAtlasSprite) e.getValue();
				long v = e.getKey().hashCode() * 0x9E3779B97F4A7C15L ^ ((long) s.getX() << 32 | s.getY() & 0xFFFFFFFFL) ^ (long) s.contents().width() << 48;
				h += v * 0xBF58476D1CE4E5B9L ^ v >>> 31; // order-free
			}
			return h;
		} catch (Throwable t) {
			return System.nanoTime(); // unknown: treat as moved (a rebuild is safe, a missed one swaps textures)
		}
	}
}
