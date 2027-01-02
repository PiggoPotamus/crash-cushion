package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.FreezeGuard;
import net.minecraft.client.particle.SingleQuadParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// see FreezeGuard
@Mixin(SingleQuadParticle.class)
public abstract class RecoverParticleMixin {
	@Inject(
		method = "extract(Lnet/minecraft/client/renderer/state/level/QuadParticleRenderState;Lnet/minecraft/client/Camera;F)V",
		at = @At("HEAD")
	)
	private void crashcushion$check(CallbackInfo ci) {
		FreezeGuard.check();
	}
}
