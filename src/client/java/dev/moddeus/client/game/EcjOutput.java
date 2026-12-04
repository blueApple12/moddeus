package dev.moddeus.client.game;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;

/**
 * ECJ output through a real directory. ECJ (the compiler on plain-JRE launcher installs) can't resolve classes from mod jars
 * when handed a ForwardingJavaFileManager: every snippet and mod build in the jar install failed with "The import
 * dev.moddeus... cannot be resolved" (reproduced in the live game: plain manager ok, wrapped one fails). So ECJ gets the plain
 * manager with its class output set to a temp dir, and the classes are read back from there. javac keeps the in-memory path.
 */
final class EcjOutput {
	private EcjOutput() {}

	/** Points the manager's class output at a new temp dir and returns it. */
	static Path to(StandardJavaFileManager std, String prefix) throws Exception {
		Path dir = Files.createTempDirectory(prefix);
		std.setLocation(StandardLocation.CLASS_OUTPUT, List.of(dir.toFile()));
		return dir;
	}

	/** Class name -> bytes for every .class under dir. */
	static Map<String, byte[]> read(Path dir) throws Exception {
		Map<String, byte[]> m = new HashMap<>();
		try (Stream<Path> w = Files.walk(dir)) {
			for (Path p : (Iterable<Path>) w.filter(p -> p.toString().endsWith(".class"))::iterator) {
				String n = dir.relativize(p).toString().replace(File.separatorChar, '.');
				m.put(n.substring(0, n.length() - 6), Files.readAllBytes(p));
			}
		}
		return m;
	}

	/** The source a compiled class came from (top-level name + package path), or null. */
	static Path source(String cls, List<Path> sources) {
		String top = cls.contains("$") ? cls.substring(0, cls.indexOf('$')) : cls;
		String tail = File.separator + top.replace('.', File.separatorChar) + ".java";
		for (Path s : sources) if (s.toAbsolutePath().normalize().toString().endsWith(tail)) return s;
		return null;
	}

	static void delete(Path dir) {
		if (dir == null) return;
		try (Stream<Path> w = Files.walk(dir)) { w.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); } catch (Exception ignored) {}
	}
}
