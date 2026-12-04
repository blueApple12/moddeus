package dev.moddeus.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.moddeus.live.OnReload;
import dev.moddeus.live.Workspace;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.time.Duration;

/**
 * Quitting Minecraft stops every Claude: tells the bridge (tools/bridge/bridge.mjs, cmd "quit") to end all its Claude Code
 * sessions and the voice, then exit. Chats are kept in sessions.json and resume on the next launch.
 */
public final class QuitHook {
	private QuitHook() {}

	@OnReload
	public static void init() {
		if (System.getProperties().putIfAbsent("moddeus.quithook", Boolean.TRUE) == null)
			ClientLifecycleEvents.CLIENT_STOPPING.register(QuitHook::stopping);
	}

	static void stopping(Minecraft mc) {
		if (dev.moddeus.client.game.BgMode.ON) return; // the background game never stops the player's chats
		try {
			if (Workspace.project == null) return;
			var info = Workspace.project.resolve("run/moddeus/bridge.json");
			if (!Files.exists(info)) return;
			JsonObject j = JsonParser.parseString(Files.readString(info)).getAsJsonObject();
			URI uri = URI.create("http://127.0.0.1:" + j.get("port").getAsInt() + "/cmd?t=" + j.get("token").getAsString());
			HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build().send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(2))
				.POST(HttpRequest.BodyPublishers.ofString("{\"type\":\"quit\"}")).build(), HttpResponse.BodyHandlers.discarding());
		} catch (Throwable ignored) {} // bridge not running: nothing to stop
	}
}
