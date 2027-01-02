package com.crashcushion.mixin.world;

import com.crashcushion.guard.particle.ParticleGuard;
import net.minecraft.client.renderer.LevelEventHandler;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// Some block effects take their particle count from the server, up to two billion of them.
@Mixin(LevelEventHandler.class)
public abstract class LevelEventHandlerMixin {
	@ModifyVariable(method = "levelEvent", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private int crashcushion$limitCount(int data, int type, BlockPos pos, int sameData) {
		return ParticleGuard.limitEventData(type, data);
	}
}
