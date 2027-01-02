package com.crashcushion.mixin.particle;

import com.crashcushion.guard.particle.ParticleGuard;
import com.crashcushion.guard.recover.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// particles the client makes by itself (spawner poofs, effect clouds, block effects...)
@Mixin(ClientLevel.class)
public abstract class ClientLevelParticleMixin {
	@WrapOperation(
		method = "doAddParticle",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/particle/ParticleEngine;createParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)Lnet/minecraft/client/particle/Particle;"
		)
	)
	private Particle crashcushion$localBudget(ParticleEngine engine, ParticleOptions options, double x, double y,
			double z, double xd, double yd, double zd, Operation<Particle> original) {
		FreezeGuard.check();
		return ParticleGuard.allowLocal() ? original.call(engine, options, x, y, z, xd, yd, zd) : null;
	}
}
