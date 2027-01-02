package com.crashcushion.mixin.world;

import com.crashcushion.guard.DrawPass;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// See DrawPass. Not inside these two, since the shadows use the second one as well.
@Mixin(LevelRenderer.class)
public abstract class LevelExtractorMixin {
	@Inject(
		method = "extractLevel",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/LevelRenderer;extractVisibleEntities(Lnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/culling/Frustum;Lnet/minecraft/client/DeltaTracker;Lnet/minecraft/client/renderer/state/level/LevelRenderState;)V"
		)
	)
	private void crashcushion$start(CallbackInfo ci) {
		DrawPass.startMainView();
	}

	@Inject(
		method = "extractLevel",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/LevelRenderer;extractVisibleBlockEntities(Lnet/minecraft/client/Camera;FLnet/minecraft/client/renderer/state/level/LevelRenderState;)V",
			shift = At.Shift.AFTER
		)
	)
	private void crashcushion$end(CallbackInfo ci) {
		DrawPass.setMain(false);
	}
}
