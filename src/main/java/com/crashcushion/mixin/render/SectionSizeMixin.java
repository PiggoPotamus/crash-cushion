package com.crashcushion.mixin.render;

import com.crashcushion.config.Config;
import com.crashcushion.guard.world.SectionSize;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.mojang.blaze3d.vertex.MeshData;
import java.util.Map;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

// see SectionSize
@Mixin(SectionCompiler.class)
public abstract class SectionSizeMixin {
	// No more blocks once it's full. Not for each side, other mods add those in their own way.
	@WrapWithCondition(
		method = "compile",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/client/renderer/block/BlockQuadOutput;FFFLnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;J)V"
		)
	)
	private boolean crashcushion$fits(ModelBlockRenderer renderer, BlockQuadOutput output, float x, float y, float z,
			BlockAndTintGetter level, BlockPos pos, BlockState state, BlockStateModel model, long seed,
			@Local Map<ChunkSectionLayer, ?> layers, @Share("blocks") LocalIntRef blocks) {
		int done = blocks.get();
		if (done < 0) return false;
		blocks.set(done + 1);
		if (done % 16 != 0 || !Config.packFixes) return true; // looking each time adds up
		int bytes = SectionSize.bytes();
		for (Object builder : layers.values()) if (((SectionSize.Builder) builder).crashcushion$full(bytes)) {
			blocks.set(-1);
			return false;
		}
		return true;
	}

	// The last block can still be too much, and there's water and lava.
	@WrapOperation(
		method = "compile",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/BufferBuilder;build()Lcom/mojang/blaze3d/vertex/MeshData;")
	)
	private @Nullable MeshData crashcushion$cut(@Coerce Object builder, Operation<MeshData> original, @Local ChunkSectionLayer layer) {
		if (!Config.packFixes) return original.call(builder);
		((SectionSize.Builder) builder).crashcushion$cut(layer == ChunkSectionLayer.TRANSLUCENT);
		return original.call(builder);
	}
}
