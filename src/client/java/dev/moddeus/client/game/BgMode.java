package dev.moddeus.client.game;

import dev.moddeus.Moddeus;
import net.minecraft.client.Minecraft;

/**
 * Background game (node tools/mc.mjs bg start, Gradle run "bg", -Dmoddeus.bg=true): a second dev client agents check
 * things in, never a window the player sees. Created hidden (HiddenWindowMixin), muted and never paused (run-bg/options.txt),
 * no bridge (no Claude chats, QuitHook never stops the player's), own temp world. Quits itself after 15 idle minutes.
 * The player once got a Minecraft window popped up mid-game by an agent "checking" a UI fix (2026-12-04).
 */
public final class BgMode {
	private BgMode() {}

	public static final boolean ON = Boolean.getBoolean("moddeus.bg");
	static final long IDLE_MS = 15 * 60_000L;
	private static volatile long lastUse = System.currentTimeMillis();

	/** SDL window flags for Window.createWindow: + SDL_WINDOW_HIDDEN (0x8) in the background game. */
	public static long windowFlags(long flags) { return ON ? flags | 0x8L : flags; }

	/** Every Game API call: the agent is still using it. */
	public static void touch() { lastUse = System.currentTimeMillis(); }

	public static void start() {
		if (!ON || System.getProperties().putIfAbsent("moddeus.bgwatch", Boolean.TRUE) != null) return;
		Moddeus.LOG.info("Background game: hidden window, no bridge, quits after {} idle min", IDLE_MS / 60_000);
		Thread t = new Thread(BgMode::watch, "Moddeus-bg-idle");
		t.setDaemon(true);
		t.start();
	}

	static void watch() {
		while (true) {
			try { Thread.sleep(30_000); } catch (InterruptedException e) { return; }
			if (System.currentTimeMillis() - lastUse < IDLE_MS) continue;
			Moddeus.LOG.info("Background game idle: quitting");
			Minecraft mc = Minecraft.getInstance();
			mc.execute(mc::stop);
			return;
		}
	}
}
