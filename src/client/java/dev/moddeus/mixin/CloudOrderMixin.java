package dev.moddeus.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.commands.RenderPass;
import dev.moddeus.client.RenderOrder;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Classic transparency: move the after-terrain phase (particles + VFX) from before clouds to after them (logic in RenderOrder,
 * hot-swappable). WrapOperation (not Redirect) so other mods can wrap the same call, and require 0 so a renderer mod that
 * reshapes this method (Sodium, Iris...) just keeps vanilla order instead of crashing the game.
 */
@Mixin(LevelRenderer.class)
public abstract class CloudOrderMixin {
	@WrapOperation(method = "executeClassicTransparency", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;executeTranslucentAfterTerrain(Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
	private void moddeus$early(FeatureRenderDispatcher.PreparedFrame f, RenderPass p, Operation<Void> op) { if (RenderOrder.early()) op.call(f, p); }

	@Inject(method = "executeClassicTransparency", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/WeatherEffectRenderer;render(Lnet/minecraft/client/renderer/state/level/WeatherRenderState;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
	private void moddeus$late(ChunkSectionsToRender s, FeatureRenderDispatcher.PreparedFrame f, RenderPass p, CallbackInfo ci) { RenderOrder.late(f, p); }
}
