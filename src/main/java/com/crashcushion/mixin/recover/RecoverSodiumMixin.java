package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

// The same as RecoverSectionMixin, for Sodium, which builds chunks itself.
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer", remap = false)
public abstract class RecoverSodiumMixin {
	@WrapMethod(method = "renderModel", require = 0)
	private void crashcushion$block(BlockStateModel model, BlockState state, BlockPos pos, BlockPos origin, Operation<Void> original) {
		try {
			original.call(model, state, pos, origin);
		} catch (Throwable e) {
			if (!FreezeGuard.skip(e)) throw e;
		}
	}
}
