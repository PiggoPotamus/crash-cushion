package com.crashcushion.mixin.entity;

import com.crashcushion.guard.entity.EntityGuard;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LightningBoltRenderer;
import net.minecraft.client.renderer.entity.state.LightningBoltRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Every bolt is 896 vertices, all bolts share one buffer per frame, and bolts are never culled.
// About 18.7k bolts on screen at once hits the 16,777,215 vertex limit and crashes
// ("Trying to write too many vertices"). This cap works even with the entity limiter off.
@Mixin(LightningBoltRenderer.class)
public abstract class LightningBoltRendererMixin {
	@Inject(
		method = "submit(Lnet/minecraft/client/renderer/entity/state/LightningBoltRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
		at = @At("HEAD"),
		cancellable = true
	)
	private void crashcushion$cap(LightningBoltRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
			CameraRenderState camera, CallbackInfo ci) {
		if (!EntityGuard.drawBolt()) ci.cancel();
	}
}
