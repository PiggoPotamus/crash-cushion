package com.crashcushion.mixin.entity;

import com.crashcushion.guard.entity.ShadowGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// see ShadowGuard
@Mixin(EntityRenderer.class)
public abstract class EntityRendererShadowMixin<S extends EntityRenderState> {
	@Shadow protected abstract float getShadowStrength(S state);

	@ModifyExpressionValue(
		method = "extractShadow",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;getShadowRadius(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;)F"
		)
	)
	private float crashcushion$shadowBudget(float radius, @Local(argsOnly = true) S state) {
		return ShadowGuard.radius(radius, this.getShadowStrength(state), state.distanceToCameraSq);
	}

	@ModifyExpressionValue(
		method = "extractShadow",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;getShadowStrength(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;)F"
		)
	)
	private float crashcushion$shadowStrength(float strength) {
		return ShadowGuard.strength(strength);
	}
}
