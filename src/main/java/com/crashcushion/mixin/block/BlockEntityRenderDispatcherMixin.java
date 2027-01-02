package com.crashcushion.mixin.block;

import com.crashcushion.guard.block.BlockEntityDrawing;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin {
	@Shadow private Vec3 cameraPos;

	@Inject(
		method = "tryExtractRenderState",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;createRenderState()Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;"
		),
		cancellable = true
	)
	private void crashcushion$budget(BlockEntity blockEntity, float partialTicks,
			ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress, boolean global,
			CallbackInfoReturnable<Object> cir) {
		if (!BlockEntityDrawing.draw(blockEntity, cameraPos)) cir.setReturnValue(null);
	}
}
