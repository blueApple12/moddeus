package dev.moddeus.client;

import dev.moddeus.Moddeus;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;

/**
 * A world's Fabric registry snapshot (&lt;world&gt;/data/fabric/registry_entries.dat) that names a namespace nothing registers
 * any more (a deleted Moddeus mod, an uninstalled jar) stops that world on Fabric's "Missing content detected" screen.
 * At client start (every mod's main entrypoint has registered by then) such snapshots move to &lt;game&gt;/moddeus/quarantine;
 * Fabric writes a fresh one on the next save. Dev's tools/preflight.mjs does the same before launch; this also covers jar
 * installs (a player's world kept 88 entries of two removed mods).
 */
public final class RegistrySnapshots {
	private RegistrySnapshots() {}

	public static void check() {
		try {
			Path game = FabricLoader.getInstance().getGameDir(), saves = game.resolve("saves");
			if (!Files.isDirectory(saves)) return;
			Set<String> alive = new HashSet<>();
			for (Registry<?> r : BuiltInRegistries.REGISTRY) for (Identifier id : r.keySet()) alive.add(id.getNamespace());
			try (var worlds = Files.list(saves)) {
				for (Path w : (Iterable<Path>) worlds::iterator) {
					Path f = w.resolve("data/fabric/registry_entries.dat");
					if (!Files.isRegularFile(f)) continue;
					Set<String> gone = new TreeSet<>();
					collect(NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap()), alive, gone);
					if (gone.isEmpty()) continue;
					Path q = game.resolve("moddeus/quarantine");
					Files.createDirectories(q);
					Path to = q.resolve(w.getFileName() + "-registry_entries-" + System.currentTimeMillis() + ".dat");
					Files.move(f, to, StandardCopyOption.REPLACE_EXISTING);
					Moddeus.LOG.info("World '{}' listed removed mods ({}): registry snapshot moved to {}", w.getFileName(), String.join(", ", gone), to);
				}
			}
		} catch (Throwable t) { Moddeus.LOG.warn("Registry snapshot check failed", t); }
	}

	/** Every "ns:path" string anywhere in the tag: namespaces nothing registers go into gone. */
	static void collect(Tag t, Set<String> alive, Set<String> gone) {
		if (t instanceof CompoundTag c) { for (String k : c.keySet()) collect(c.get(k), alive, gone); return; }
		if (t instanceof ListTag l) { for (Tag e : l) collect(e, alive, gone); return; }
		if (t == null) return;
		t.asString().ifPresent(s -> {
			int i = s.indexOf(':');
			if (i > 0 && Identifier.tryParse(s) != null && !alive.contains(s.substring(0, i))) gone.add(s.substring(0, i));
		});
	}
}
