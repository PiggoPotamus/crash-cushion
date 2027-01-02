package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.Broken;
import com.crashcushion.guard.recover.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;

// see FreezeGuard
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class RecoverBlockEntityMixin {
	@WrapMethod(method = "tryExtractRenderState")
	private BlockEntityRenderState crashcushion$extract(BlockEntity block, float partialTick,
			ModelFeatureRenderer.CrumblingOverlay breaking, boolean global,
			Operation<BlockEntityRenderState> original) {
		FreezeGuard.check();
		if (Broken.isHidden(block)) return null;
		BlockEntityRenderState[] state = {null};
		FreezeGuard.visual(() -> Broken.drawnBlockEntity(block), () -> state[0] = original.call(block, partialTick, breaking, global));
		if (state[0] instanceof Broken.DrawnBlock drawn) drawn.crashcushion$setBlock(block);
		return state[0];
	}

	// Half of it can be written already, so the frame is lost too.
	@WrapMethod(method = "submit")
	private void crashcushion$submit(BlockEntityRenderState state, PoseStack pose, SubmitNodeCollector nodes,
			CameraRenderState camera, Operation<Void> original) {
		FreezeGuard.check();
		try {
			original.call(state, pose, nodes, camera);
		} catch (Throwable e) {
			if (state instanceof Broken.DrawnBlock drawn) FreezeGuard.blame(() -> Broken.drawnBlockEntity(drawn.crashcushion$block()));
			throw e;
		}
	}
}
