package dev.moddeus.content;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

/**
 * Physics specs carry GLOBAL block-state ids ("body#x,y,z,sid;..." / "x#sid"). Those ids follow registration order of every
 * block (vanilla, live-registered mod blocks, other installed mods), so a body saved before a restart, a new mod block or a
 * different mod list came back as other blocks: the physics "texture swap". Saves add a palette (sid=block state by name)
 * and loads map each sid to today's id for that state. Runtime specs stay numeric (fast, synced as-is).
 */
public final class PhysicsSave {
	private PhysicsSave() {}

	/** "sid=minecraft:oak_log[axis=y]|sid=..." for every state id the spec uses. */
	public static String palette(String spec) {
		StringBuilder sb = new StringBuilder();
		for (int sid : ids(spec)) {
			if (sid < 0) continue;
			var st = Block.BLOCK_STATE_REGISTRY.byId(sid);
			if (st == null) continue;
			if (!sb.isEmpty()) sb.append('|');
			sb.append(sid).append('=').append(BlockStateParser.serialize(st));
		}
		return sb.toString();
	}

	/** The spec with every saved sid replaced by today's id of the same block state (-1 = that block no longer exists). */
	public static String remap(String spec, String palette) {
		if (palette == null || palette.isBlank()) return spec; // saved before palettes: nothing to map with
		Map<Integer, Integer> to = new HashMap<>();
		boolean changed = false;
		for (String e : palette.split("\\|")) {
			int eq = e.indexOf('=');
			if (eq <= 0) continue;
			int old;
			try { old = Integer.parseInt(e.substring(0, eq).trim()); } catch (NumberFormatException x) { continue; }
			int now;
			try { now = Block.getId(BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, e.substring(eq + 1), false).blockState()); }
			catch (Exception x) { now = -1; }
			to.put(old, now);
			changed |= now != old;
		}
		if (!changed) return spec;
		int h = spec.indexOf('#');
		if (h < 0) return spec;
		String head = spec.substring(0, h + 1), tail = spec.substring(h + 1);
		if (!spec.substring(0, h).endsWith(":body")) {
			try { return head + to.getOrDefault(Integer.parseInt(tail.trim()), Integer.parseInt(tail.trim())); } catch (NumberFormatException x) { return spec; }
		}
		StringBuilder sb = new StringBuilder(head);
		String[] cells = tail.split(";");
		for (int i = 0; i < cells.length; i++) {
			if (i > 0) sb.append(';');
			String[] p = cells[i].split(",");
			if (p.length < 4) { sb.append(cells[i]); continue; }
			int sid;
			try { sid = Integer.parseInt(p[3].trim()); } catch (NumberFormatException x) { sb.append(cells[i]); continue; }
			sb.append(p[0]).append(',').append(p[1]).append(',').append(p[2]).append(',').append(to.getOrDefault(sid, sid));
		}
		return sb.toString();
	}

	static Set<Integer> ids(String spec) {
		Set<Integer> out = new LinkedHashSet<>();
		int h = spec.indexOf('#');
		if (h < 0) return out;
		String tail = spec.substring(h + 1);
		try {
			if (spec.substring(0, h).endsWith(":body")) {
				for (String c : tail.split(";")) { String[] p = c.split(","); if (p.length >= 4) out.add(Integer.parseInt(p[3].trim())); }
			} else if (!tail.isBlank()) out.add(Integer.parseInt(tail.trim()));
		} catch (NumberFormatException ignored) {}
		return out;
	}
}
