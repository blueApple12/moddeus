package dev.moddeus.mixin;

import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lithium compat. Lithium's movement code skips Level.getEntityCollisions (LevelCollisionMixin) and gathers entity boxes
 * itself, one whole AABB per entity: physics bodies collided as one big box (tilted ones wrong). Route it through
 * Collisions like vanilla's path. No Lithium = nothing applies (@Pseudo, require 0). Needs a restart to change.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.lithium.common.entity.LithiumEntityCollisions")
public abstract class LithiumCollisionsMixin {
	@Inject(method = "appendEntityCollisions", at = @At("HEAD"), cancellable = true, require = 0)
	private static void moddeus$cells(List<VoxelShape> out, Level level, Entity entity, AABB box, CallbackInfo ci) {
		out.addAll(dev.moddeus.content.Collisions.entities(level, entity, box));
		ci.cancel();
	}
}
