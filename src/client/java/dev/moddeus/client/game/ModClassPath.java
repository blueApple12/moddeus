package dev.moddeus.client.game;

import dev.moddeus.Moddeus;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin;

/**
 * Compile classpath for in-game javac/ECJ (game run snippets, SourceBuild). A real launcher (Modrinth, Prism, vanilla) loads
 * mod jars through Knot, so neither the launcher classpath nor java.class.path lists them: in the jar install every snippet
 * and every mod build failed with "The import dev.moddeus... cannot be resolved". This adds each loaded mod's file; nested
 * (jar-in-jar) mods such as Fabric API's modules live only in memory, so they are copied once into <gameDir>/moddeus/cp.
 */
public final class ModClassPath {
	private ModClassPath() {}

	public static List<Path> files() {
		List<Path> out = new ArrayList<>();
		Path cache = FabricLoader.getInstance().getGameDir().resolve("moddeus/cp");
		for (ModContainer m : FabricLoader.getInstance().getAllMods()) {
			try { Path p = file(m, cache, 0); if (p != null) out.add(p); }
			catch (Throwable t) { Moddeus.LOG.warn("ModClassPath: skipped {}: {}", m.getMetadata().getId(), t.toString()); }
		}
		return out;
	}

	static Path file(ModContainer m, Path cache, int depth) throws IOException {
		ModOrigin o = m.getOrigin();
		if (o.getKind() == ModOrigin.Kind.PATH) {
			for (Path p : o.getPaths()) if (Files.exists(p)) return p;
			return null;
		}
		if (o.getKind() != ModOrigin.Kind.NESTED || depth > 6) return null;
		ModContainer parent = FabricLoader.getInstance().getModContainer(o.getParentModId()).orElse(null);
		Path pf = parent == null ? null : file(parent, cache, depth + 1);
		if (pf == null || !Files.isRegularFile(pf)) return null;
		Path dst = cache.resolve(m.getMetadata().getId() + "-" + m.getMetadata().getVersion().getFriendlyString().replaceAll("[^\\w.+-]", "_") + ".jar");
		if (Files.isRegularFile(dst)) return dst; // versioned name: an update gets a new file
		try (ZipFile z = new ZipFile(pf.toFile())) {
			var e = z.getEntry(o.getParentSubLocation());
			if (e == null) return null;
			Files.createDirectories(cache);
			Path tmp = dst.resolveSibling(dst.getFileName() + ".tmp");
			try (var in = z.getInputStream(e)) { Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING); }
			Files.move(tmp, dst, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		}
		return dst;
	}
}
