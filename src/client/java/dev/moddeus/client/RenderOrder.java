package dev.moddeus.client;

import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;

/**
 * Called by CloudOrderMixin: the after-terrain phase (particles, VFX) runs after clouds instead of before, so clouds don't paint
 * over them. Only deferred while the late hook really runs: if another mod moved or removed the weather call, a deferred phase
 * would never run (no particles, no VFX), so one missed late call switches back to vanilla order.
 */
public final class RenderOrder {
	public static boolean afterClouds = true;
	static boolean lateWorks, deferred;

	/** Early spot (vanilla order). True = run the phase here. */
	public static boolean early() {
		if (deferred) lateWorks = false; // last frame's late hook never came
		deferred = afterClouds && lateWorks;
		return !deferred;
	}

	/** Late spot (after clouds). */
	public static void late(FeatureRenderDispatcher.PreparedFrame f, RenderPass p) {
		lateWorks = true;
		if (deferred) { deferred = false; f.executeTranslucentAfterTerrain(p); }
	}

	/** Old entry point (kept for callers compiled against it). */
	public static void afterTerrain(FeatureRenderDispatcher.PreparedFrame f, RenderPass p, boolean late) {
		if (late) late(f, p);
		else if (early()) f.executeTranslucentAfterTerrain(p);
	}
}
