package dev.moddeus.live;

import dev.moddeus.Moddeus;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Where Claude works. Dev mode: the Gradle project (-Dmoddeus.project, game runs in &lt;project&gt;/run).
 * Portable mode (the mod jar dropped into any launcher instance, no JBR/agent/Gradle): the workspace is ~/Moddeus,
 * unpacked from the jar's workspace.zip (tools, skills, CLAUDE.md), &lt;workspace&gt;/run links to the instance folder so the
 * tools' run/... paths work, mod sources compile in game (SourceBuild) and load as generations (Gens, no agent),
 * and &lt;workspace&gt;/src/main/resources is added as a root of this mod so its content/assets/data load like built-in ones.
 */
public final class Workspace {
	public static final String NAME = "Moddeus";
	public static Path project;
	/** True when there is no Gradle build: compile in game, resources straight from src/main/resources. */
	public static boolean portable;

	private Workspace() {}

	/** First thing in onInitialize (before content loads). */
	public static void init() {
		try {
			String prop = System.getProperty("moddeus.project");
			if (prop != null) project = Path.of(prop).toAbsolutePath().normalize();
			else {
				project = Path.of(System.getProperty("user.home"), NAME).toAbsolutePath();
				System.setProperty("moddeus.project", project.toString());
			}
			portable = !Files.exists(project.resolve("gradlew")) && !Files.exists(project.resolve("gradlew.bat"));
			if (!portable) return;
			Moddeus.LOG.info("{} portable mode, workspace {}", NAME, project);
			Files.createDirectories(project.resolve("src/main/resources"));
			Files.createDirectories(project.resolve("src/main/java"));
			Files.createDirectories(project.resolve("src/client/java"));
			unpack();
			linkRun(FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize());
			addResourceRoot(project.resolve("src/main/resources"));
		} catch (Throwable t) {
			Moddeus.LOG.error("Workspace setup failed", t);
		}
	}

	/**
	 * Managed files (tools, skills, docs) are re-extracted when the mod version changes; user files are never in the zip.
	 * Chats edit managed files too (guides, effort levels): a manifest of what was shipped tells their edits apart. An edited
	 * file the update didn't change stays as is; one both changed is saved as <file>.local and tools/lessons.md (injected on
	 * every prompt) asks the next chat to merge it back. Before this, every update silently wiped what the chats had learned.
	 */
	static void unpack() throws Exception {
		String ver = FabricLoader.getInstance().getModContainer(Moddeus.MOD_ID).map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("dev");
		Path stamp = project.resolve(".workspace-version");
		if (Files.exists(stamp) && Files.readString(stamp).strip().equals(ver)) return;
		try (InputStream in = Workspace.class.getResourceAsStream("/workspace.zip")) {
			if (in == null) { Moddeus.LOG.warn("no workspace.zip in the jar"); return; }
			extract(in, ver);
		}
		Files.writeString(stamp, ver);
	}

	/** Unpacks workspace.zip into project, keeping chat edits (see unpack). Returns the files written. */
	static int extract(InputStream zip, String ver) throws Exception {
		Path manifest = project.resolve(".workspace-files");
		java.util.Map<String, Long> shipped = new java.util.HashMap<>(); // path -> CRC of the copy last extracted
		if (Files.exists(manifest)) for (String l : Files.readAllLines(manifest)) {
			int tab = l.lastIndexOf('\t');
			if (tab > 0) try { shipped.put(l.substring(0, tab), Long.parseLong(l.substring(tab + 1))); } catch (NumberFormatException ignored) {}
		}
		List<String> kept = new ArrayList<>(), saved = new ArrayList<>();
		StringBuilder man = new StringBuilder();
		int n = 0;
		try (ZipInputStream z = new ZipInputStream(zip)) {
			for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
				Path out = project.resolve(e.getName()).normalize();
				if (!out.startsWith(project)) continue; // zip-slip guard
				if (e.isDirectory()) { Files.createDirectories(out); continue; }
				byte[] b = z.readAllBytes();
				long crc = crc(b);
				man.append(e.getName()).append('\t').append(crc).append('\n');
				Long was = shipped.get(e.getName());
				long cur = was != null && Files.exists(out) ? crc(Files.readAllBytes(out)) : -1;
				if (was != null && cur != -1 && cur != was && cur != crc) { // a chat edited it (already equal to the new file = no conflict)
					if (crc == was) { kept.add(e.getName()); continue; } // this update didn't touch it: their version stays
					Files.copy(out, out.resolveSibling(out.getFileName() + ".local"), StandardCopyOption.REPLACE_EXISTING);
					saved.add(e.getName());
				}
				Files.createDirectories(out.getParent());
				Files.write(out, b);
				n++;
			}
		}
		Files.writeString(manifest, man);
		if (!saved.isEmpty()) {
			Path lessons = project.resolve("tools/lessons.md");
			String head = Files.exists(lessons) ? "" : "== YOUR LESSONS (from player feedback; apply to EVERY mod) ==\n";
			Files.createDirectories(lessons.getParent());
			Files.writeString(lessons, head + "- Moddeus " + ver + " updated files your chats had edited: " + String.join(", ", saved)
				+ ". Your versions are next to them as <file>.local: merge every rule or fix the new file lacks into it, then delete the .local files and this line.\n",
				java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
		}
		Moddeus.LOG.info("Workspace: unpacked {} files ({}), kept {} edited by chats, {} saved as .local", n, ver, kept.size(), saved.size());
		return n;
	}

	static long crc(byte[] b) { var c = new java.util.zip.CRC32(); c.update(b); return c.getValue(); }

	/** &lt;workspace&gt;/run -> the game folder (junction on Windows: no admin rights needed). */
	static void linkRun(Path game) throws Exception {
		Path run = project.resolve("run");
		if (Files.exists(run, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
			if (Files.isDirectory(run) && run.toRealPath().equals(game.toRealPath())) return;
			if (!isLink(run)) { Moddeus.LOG.warn("{} is a real folder, not linking it to {}", run, game); return; }
			if (windows()) new ProcessBuilder("cmd", "/c", "rmdir", run.toString()).start().waitFor(); // removes only the junction
			else Files.delete(run);
		}
		if (windows()) new ProcessBuilder("cmd", "/c", "mklink", "/J", run.toString(), game.toString()).start().waitFor();
		else Files.createSymbolicLink(run, game);
	}

	static boolean isLink(Path p) {
		try {
			if (Files.isSymbolicLink(p)) return true;
			var a = Files.readAttributes(p, java.nio.file.attribute.BasicFileAttributes.class, java.nio.file.LinkOption.NOFOLLOW_LINKS);
			return a.isOther() || !p.toRealPath().equals(p.toAbsolutePath().normalize()); // junctions
		} catch (Exception e) { return false; }
	}

	public static boolean windows() { return System.getProperty("os.name", "").toLowerCase().contains("win"); }

	/** Workspace resources win over the jar's (same path = override). Fabric's resource packs read getRootPaths(). */
	static void addResourceRoot(Path dir) throws Exception {
		var c = FabricLoader.getInstance().getModContainer(Moddeus.MOD_ID).orElseThrow();
		List<Path> roots = new ArrayList<>();
		roots.add(dir);
		for (Path r : c.getRootPaths()) if (!r.equals(dir)) roots.add(r);
		var f = c.getClass().getDeclaredField("roots");
		f.setAccessible(true);
		f.set(c, java.util.Collections.unmodifiableList(roots));
	}
}
