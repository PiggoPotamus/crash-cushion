package com.crashcushion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.crashcushion.guard.ParticleGuard;
import net.minecraft.world.entity.AreaEffectCloud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// a cloud makes pi * radius^2 particles every tick (3217 at the max radius of 32)
@Mixin(AreaEffectCloud.class)
public abstract class AreaEffectCloudMixin {
	@ModifyExpressionValue(method = "clientTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;ceil(F)I"))
	private int crashcushion$cloudBudget(int count) {
		return ParticleGuard.allowCloud(count);
	}
}
