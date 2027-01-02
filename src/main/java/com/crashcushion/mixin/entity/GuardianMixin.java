package com.crashcushion.mixin.entity;

import com.crashcushion.guard.particle.ParticleGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Guardian;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// The beam makes bubbles along its whole length every tick, however far away the target is.
@Mixin(Guardian.class)
public abstract class GuardianMixin {
	@ModifyExpressionValue(
		method = "aiStep",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/entity/monster/Guardian;getActiveAttackTarget()Lnet/minecraft/world/entity/LivingEntity;"
		)
	)
	private LivingEntity crashcushion$farTarget(LivingEntity target) {
		return target != null && ParticleGuard.beamTooLong(((Guardian) (Object) this).distanceToSqr(target)) ? null : target;
	}
}
