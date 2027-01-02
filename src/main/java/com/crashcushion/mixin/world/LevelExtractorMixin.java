package com.crashcushion.mixin.world;

import com.crashcushion.guard.DrawPass;
import com.crashcushion.guard.entity.EntityGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// see DrawPass
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
	// Not inside isEntityVisible: the hitboxes ask that too, and would use up the budget again. The
	// second one is how it looks in 26.2.
	@ModifyExpressionValue(
		method = "extractVisibleEntities",
		at = {
			@At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;isEntityVisible(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDDFJ)Z"),
			@At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;isEntityVisible(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDD)Z")
		}
	)
	private boolean crashcushion$entityBudget(boolean visible, @Local Entity entity, @Local(argsOnly = true) Camera camera) {
		return visible && EntityGuard.draw(entity, entity.distanceToSqr(camera.position()));
	}

	@Inject(method = "extract", at = @At("HEAD"))
	private void crashcushion$start(CallbackInfo ci) {
		DrawPass.startMainView();
	}

	@Inject(method = "extract", at = @At("RETURN"))
	private void crashcushion$end(CallbackInfo ci) {
		DrawPass.setMain(false);
	}
}
