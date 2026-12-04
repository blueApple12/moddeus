package dev.moddeus.client.game;

import com.google.gson.JsonArray;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Build-time check for input code written for older Minecraft. 26.3 uses SDL numbers (mouse left 1 / middle 2 / right 3,
 * key scancodes: Enter 40, Esc 41), so GLFW-era code (left = 0, Enter = 257) compiles fine and then silently ignores the
 * player: "left click does nothing" came back in mod after mod. SourceBuild runs this on every compile; a hit is a compile
 * error (file held, old class stays) whose message names the right constant, so no mod can ship the bug.
 */
public final class InputCheck {
	private InputCheck() {}

	static final String FIX_MOUSE = "26.3 mouse buttons are SDL numbers (left 1, middle 2, right 3): compare with InputConstants.MOUSE_BUTTON_LEFT / _RIGHT / _MIDDLE (com.mojang.blaze3d.platform.InputConstants), or use ModGui ui.click / ui.rightClick";
	static final String FIX_KEY = "26.3 keys are SDL scancodes: compare with InputConstants.KEY_* (KEY_RETURN, KEY_ESCAPE, KEY_SPACE, KEY_A...), never raw numbers or GLFW codes";

	record Rule(Pattern p, String why) {}

	static final List<Rule> RULES = List.of(
		new Rule(Pattern.compile("\\bGLFW_MOUSE_BUTTON_"), FIX_MOUSE),
		new Rule(Pattern.compile("\\bglfwGetMouseButton\\s*\\("), FIX_MOUSE + "; held state: mc.mouseHandler.isLeftPressed() / isRightPressed()"),
		new Rule(Pattern.compile("\\.button\\(\\)\\s*(==|!=|<=|>=|<|>)\\s*-?\\d"), FIX_MOUSE),
		new Rule(Pattern.compile("\\d\\s*(==|!=)\\s*[\\w.]*\\.button\\(\\)"), FIX_MOUSE),
		new Rule(Pattern.compile("\\bboolean\\s+mouse(Clicked|Released|Dragged)\\s*\\(\\s*double\\b"), "old signature, never called in 26.3: use mouseClicked(MouseButtonEvent e, boolean doubleClick) / mouseReleased(MouseButtonEvent e) / mouseDragged(MouseButtonEvent e, double dx, double dy) and e.button() with InputConstants.MOUSE_BUTTON_*"),
		new Rule(Pattern.compile("\\bGLFW_KEY_"), FIX_KEY),
		new Rule(Pattern.compile("\\.key\\(\\)\\s*(==|!=)\\s*\\d"), FIX_KEY),
		new Rule(Pattern.compile("\\d\\s*(==|!=)\\s*[\\w.]*\\.key\\(\\)"), FIX_KEY),
		new Rule(Pattern.compile("\\bui\\.key\\(\\s*\\d"), FIX_KEY),
		new Rule(Pattern.compile("\\bboolean\\s+keyPressed\\s*\\(\\s*int\\b"), "old signature, never called in 26.3: use keyPressed(KeyEvent e) and e.key() with InputConstants.KEY_*")
	);

	/** Adds "file:line: error: ..." lines (the format BuildSplit reads) for every hit; true = clean. */
	static boolean check(List<Path> sources, Path proj, JsonArray errs) {
		boolean ok = true;
		for (Path src : sources) {
			if (src.getFileName().toString().equals("InputCheck.java")) continue;
			List<String> lines;
			try { lines = Files.readAllLines(src); } catch (Exception e) { continue; }
			for (int i = 0; i < lines.size(); i++) {
				String l = lines.get(i), code = l.contains("//") ? l.substring(0, l.indexOf("//")) : l; // ponytail: line comments only
				if (code.trim().startsWith("*")) continue; // javadoc
				for (Rule r : RULES) {
					if (!r.p().matcher(code).find()) continue;
					ok = false;
					errs.add(proj.relativize(src).toString().replace('\\', '/') + ":" + (i + 1) + ": error: [input lint] " + r.why() + "  ->  " + code.trim());
					break;
				}
			}
		}
		return ok;
	}
}
