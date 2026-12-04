package dev.moddeus.client.ui;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;

/** "Voice 100% ▾" pill: mute Claude's spoken replies or set their volume (bridge cmd tts -> tts.json; client/TtsPlayer applies it live). */
public final class VoicePill {
	private VoicePill() {}

	/** Draws the pill left of rx and returns the new rx. */
	static int draw(ClaudeScreen s, GuiGraphicsExtractor g, int rx) {
		JsonObject t = Bridge.meta != null && Bridge.meta.has("tts") ? Bridge.meta.getAsJsonObject("tts") : null;
		boolean on = t == null || !t.has("enabled") || t.get("enabled").getAsBoolean();
		int pct = t == null || !t.has("volume") ? 100 : Math.round(t.get("volume").getAsFloat() * 100);
		String label = (on ? "Voice " + pct + "%" : "Voice muted") + " ▾";
		rx -= s.pillW(label) + 3;
		int x = rx;
		s.pill(g, rx, 4, label, !on, () -> {
			List<ClaudeScreen.Opt> o = new ArrayList<>();
			o.add(new ClaudeScreen.Opt(on ? "Mute Claude's voice" : "Unmute", false, () -> Bridge.send("tts", "enabled", !on)));
			for (int v : new int[] {100, 75, 50, 25, 10})
				o.add(new ClaudeScreen.Opt("Volume " + v + "%", on && v == pct, () -> Bridge.send("tts", "enabled", true, "volume", v / 100.0)));
			s.openMenu(x, o);
		});
		return rx;
	}
}
