package dev.moddeus.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Background game: the window is born hidden (no flash, no taskbar, no focus). 8224 = RESIZABLE | HIGH_PIXEL_DENSITY. */
@Mixin(Window.class)
abstract class HiddenWindowMixin {
	@ModifyConstant(method = "createWindow", constant = @Constant(longValue = 8224L), require = 0)
	private long moddeus$hidden(long flags) { return dev.moddeus.client.game.BgMode.windowFlags(flags); }
}
