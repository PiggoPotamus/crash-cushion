package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Chunks are built on other threads. An error there is kept and closes the game later, and every time the
// chunk is built again. Leave out the block instead.
@Mixin(SectionCompiler.class)
public abstract class RecoverSectionMixin {
	@WrapOperation(
		method = "compile",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/client/renderer/block/BlockQuadOutput;FFFLnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;J)V"
		)
	)
	private void crashcushion$block(ModelBlockRenderer renderer, BlockQuadOutput output, float x, float y, float z,
			BlockAndTintGetter level, BlockPos pos, BlockState state, BlockStateModel model, long seed,
			Operation<Void> original) {
		try {
			original.call(renderer, output, x, y, z, level, pos, state, model, seed);
		} catch (Throwable e) {
			if (!FreezeGuard.skip(e)) throw e;
		}
	}

	@WrapOperation(
		method = "compile",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/block/FluidRenderer;tesselate(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/client/renderer/block/FluidRenderer$Output;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)V"
		)
	)
	private void crashcushion$fluid(FluidRenderer renderer, BlockAndTintGetter level, BlockPos pos,
			FluidRenderer.Output output, BlockState state, FluidState fluid, Operation<Void> original) {
		try {
			original.call(renderer, level, pos, output, state, fluid);
		} catch (Throwable e) {
			if (!FreezeGuard.skip(e)) throw e;
		}
	}
}
