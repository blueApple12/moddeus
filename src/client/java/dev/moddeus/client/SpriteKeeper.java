package dev.moddeus.client;

import dev.moddeus.Moddeus;
import dev.moddeus.live.OnReload;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;

/**
 * Atlas sprites never go stale. Adding or removing a texture re-stitches the atlas: every sprite moves and becomes a NEW
 * object, so a sprite kept from before (a mod's sprite map, quad.materialInfo().sprite()) kept its old UVs and drew whatever
 * sits there now (meteors and wreck debris showed magenta wool). After every atlas upload this copies the new position into
 * every sprite object ever handed out under that name, so caching sprites anywhere is safe. A sprite looked up before its
 * texture existed is the shared missing sprite and stays missing (check contents().name() before caching those): code
 * tells "missing" apart by identity (getSprite(id) != missingSprite(), e.g. Pixels), so never hand out a stand-in for it.
 * Check: node tools/mc.mjs test sprites.
 */
public final class SpriteKeeper {
	private SpriteKeeper() {}

	/** atlas -> sprite name -> every sprite object handed out under that name */
	static Map<Identifier, Map<Identifier, List<WeakReference<TextureAtlasSprite>>>> seen;
	static Field byName, missing;
	static List<Field> geo;
	static boolean warned;

	@OnReload
	public static void init() {
		if (System.getProperties().get("moddeus.spritekeeper") != null) return;
		System.getProperties().put("moddeus.spritekeeper", Boolean.TRUE);
		ClientTickEvents.START_CLIENT_TICK.register(SpriteKeeper::tick);
	}

	static void tick(Minecraft mc) {
		try { sync(mc); }
		catch (Throwable t) { if (!warned) { warned = true; Moddeus.LOG.error("SpriteKeeper failed: cached sprites can go stale after texture changes", t); } }
	}

	static synchronized void sync(Minecraft mc) throws ReflectiveOperationException {
		if (byName == null) {
			byName = TextureAtlas.class.getDeclaredField("texturesByName"); byName.setAccessible(true);
			missing = TextureAtlas.class.getDeclaredField("missingSprite"); missing.setAccessible(true);
			List<Field> g = new ArrayList<>();
			for (Field f : TextureAtlasSprite.class.getDeclaredFields()) if (!Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); g.add(f); }
			geo = g;
		}
		if (seen == null) seen = new HashMap<>();
		List<TextureAtlas> atlases = new ArrayList<>();
		mc.getAtlasManager().forEach((id, a) -> atlases.add(a));
		for (TextureAtlas a : atlases) {
			Object m = byName.get(a);
			if (!(m instanceof Map<?, ?>) || m instanceof Kept) continue; // not uploaded yet, or this upload is handled
			@SuppressWarnings("unchecked") Map<Identifier, TextureAtlasSprite> now = (Map<Identifier, TextureAtlasSprite>) m;
			TextureAtlasSprite miss = (TextureAtlasSprite) missing.get(a);
			Map<Identifier, List<WeakReference<TextureAtlasSprite>>> names = seen.computeIfAbsent(a.location(), k -> new HashMap<>());
			for (var e : names.entrySet()) { // re-stitched: move every old object to the sprite's new place (deleted texture = missing)
				TextureAtlasSprite fresh = now.getOrDefault(e.getKey(), miss);
				for (var r : e.getValue()) { TextureAtlasSprite old = r.get(); if (old != null && fresh != null && old != fresh) copy(fresh, old); }
				e.getValue().removeIf(r -> r.get() == null);
			}
			for (var e : now.entrySet()) track(names, e.getKey(), e.getValue());
			byName.set(a, new Kept(now, names, miss)); // marks this upload handled; the next upload installs a plain map again
		}
	}

	static void copy(TextureAtlasSprite from, TextureAtlasSprite to) throws IllegalAccessException {
		for (Field f : geo) f.set(to, f.get(from));
	}

	static void track(Map<Identifier, List<WeakReference<TextureAtlasSprite>>> names, Identifier id, TextureAtlasSprite s) {
		List<WeakReference<TextureAtlasSprite>> l = names.computeIfAbsent(id, k -> new ArrayList<>());
		for (var r : l) if (r.get() == s) return;
		l.add(new WeakReference<>(s));
	}

	/** texturesByName as uploaded (same lookups as vanilla); its type marks the upload as handled. */
	static final class Kept extends HashMap<Identifier, TextureAtlasSprite> {
		final Map<Identifier, List<WeakReference<TextureAtlasSprite>>> names;
		final TextureAtlasSprite miss;

		Kept(Map<Identifier, TextureAtlasSprite> m, Map<Identifier, List<WeakReference<TextureAtlasSprite>>> names, TextureAtlasSprite miss) {
			super(m); this.names = names; this.miss = miss;
		}

		@Override
		public TextureAtlasSprite getOrDefault(Object key, TextureAtlasSprite def) { // TextureAtlas.getSprite
			TextureAtlasSprite s = get(key);
			return s != null ? s : def;
		}
	}

	/** Handed-out sprites that no longer match their atlas (0 = healthy), -1 = not armed on the blocks atlas. */
	public static synchronized int stale() throws ReflectiveOperationException {
		if (byName == null || seen == null) return -1;
		List<TextureAtlas> atlases = new ArrayList<>();
		Minecraft.getInstance().getAtlasManager().forEach((id, a) -> atlases.add(a));
		int n = 0;
		for (TextureAtlas a : atlases) {
			if (!(byName.get(a) instanceof Kept k)) { if (a.location().equals(TextureAtlas.LOCATION_BLOCKS)) return -1; continue; }
			for (var e : seen.getOrDefault(a.location(), Map.of()).entrySet()) {
				TextureAtlasSprite live = k.get(e.getKey());
				if (live == null) live = k.miss;
				for (var r : e.getValue()) {
					TextureAtlasSprite s = r.get();
					if (s != null && (s.getU0() != live.getU0() || s.getV0() != live.getV0() || s.getU1() != live.getU1() || s.getV1() != live.getV1())) n++;
				}
			}
		}
		return n;
	}
}
