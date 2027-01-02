package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.Broken;
import com.crashcushion.guard.recover.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import org.spongepowered.asm.mixin.Mixin;

// see FreezeGuard
@Mixin(ParticleEngine.class)
public abstract class RecoverParticlesMixin {
	@WrapMethod(method = "extract")
	private void crashcushion$extract(ParticlesRenderState state, Frustum frustum, Camera camera, float partialTick,
			Operation<Void> original) {
		try {
			original.call(state, frustum, camera, partialTick);
		} catch (Throwable e) {
			FreezeGuard.blame(Broken::particles);
			throw e;
		}
	}
}
