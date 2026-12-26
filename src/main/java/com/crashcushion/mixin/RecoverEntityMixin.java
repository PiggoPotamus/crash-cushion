package com.crashcushion.mixin;

import com.crashcushion.guard.Broken;
import com.crashcushion.guard.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// see FreezeGuard
@Mixin(EntityRenderDispatcher.class)
public abstract class RecoverEntityMixin {
	@Inject(method = "extractEntity", at = @At("HEAD"))
	private void crashcushion$check(CallbackInfoReturnable<Object> cir) {
		FreezeGuard.check();
	}

	// Half of it can be written already, so the frame is lost too.
	@WrapMethod(method = "submit")
	private void crashcushion$submit(EntityRenderState state, CameraRenderState camera, double x, double y, double z, PoseStack pose, SubmitNodeCollector nodes, Operation<Void> original) {
		FreezeGuard.check();
		try {
			original.call(state, camera, x, y, z, pose, nodes);
		} catch (Throwable e) {
			if (state instanceof Broken.Drawn drawn) FreezeGuard.blame(() -> Broken.drawnEntity(drawn.crashcushion$entity()));
			throw e;
		}
	}
}
