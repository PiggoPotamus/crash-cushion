package com.crashcushion.mixin.recover;

import com.crashcushion.guard.DrawPass;
import com.crashcushion.guard.recover.Broken;
import com.crashcushion.guard.recover.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

// see FreezeGuard
@Mixin(EntityRenderDispatcher.class)
public abstract class RecoverEntityMixin {
	@WrapMethod(method = "extractEntity")
	private EntityRenderState crashcushion$extract(Entity entity, float partialTick, Operation<EntityRenderState> original) {
		FreezeGuard.check();
		try {
			EntityRenderState state = original.call(entity, partialTick);
			if (state instanceof Broken.Drawn drawn) drawn.crashcushion$setEntity(entity.getId());
			return state;
		} catch (Throwable e) {
			// Shaders ask for these themselves. The rest is in RecoverExtractMixin.
			if (DrawPass.shadows()) FreezeGuard.blame(() -> Broken.drawnEntity(entity.getId()));
			throw e;
		}
	}

	// Half of it can be written already, so the frame is lost too.
	@WrapMethod(method = "submit")
	private void crashcushion$submit(EntityRenderState state, CameraRenderState camera, double x, double y, double z,
			PoseStack pose, SubmitNodeCollector nodes, Operation<Void> original) {
		FreezeGuard.check();
		try {
			original.call(state, camera, x, y, z, pose, nodes);
		} catch (Throwable e) {
			if (state instanceof Broken.Drawn drawn) FreezeGuard.blame(() -> Broken.drawnEntity(drawn.crashcushion$entity()));
			throw e;
		}
	}
}
