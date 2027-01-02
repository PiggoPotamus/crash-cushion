package com.crashcushion.mixin.particle;

import com.crashcushion.guard.particle.ParticleGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// trail sparks: each spark with a trail keeps adding new sparks, same budget
@Mixin(targets = "net.minecraft.client.particle.FireworkParticles$SparkParticle")
public abstract class FireworkSparkMixin {
	@WrapOperation(
		method = "tick",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;add(Lnet/minecraft/client/particle/Particle;)V")
	)
	private void crashcushion$trailBudget(ParticleEngine engine, Particle particle, Operation<Void> original) {
		if (ParticleGuard.allowSpark()) original.call(engine, particle);
	}
}
