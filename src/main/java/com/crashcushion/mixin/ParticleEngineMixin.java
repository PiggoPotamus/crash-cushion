package com.crashcushion.mixin;

import com.crashcushion.guard.ParticleGuard;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
	@Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
	private void crashcushion$limitEmitters(ParticleOptions options, double x, double y, double z, double xa, double ya, double za, CallbackInfoReturnable<Particle> cir) {
		if (!ParticleGuard.allowEmitter(options.getType())) cir.setReturnValue(null);
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void crashcushion$tick(CallbackInfo ci) {
		ParticleGuard.engineTick();
	}

	@Inject(method = "clearParticles", at = @At("HEAD"))
	private void crashcushion$clear(CallbackInfo ci) {
		ParticleGuard.clearEmitters();
	}
}
