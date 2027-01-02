package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.Broken;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

// remembers which block entity it was, for when drawing it fails
@Mixin(BlockEntityRenderState.class)
public abstract class RecoverDrawnBlockMixin implements Broken.DrawnBlock {
	@Unique private @Nullable BlockEntity crashcushion$block;

	@Override
	public void crashcushion$setBlock(BlockEntity block) {
		crashcushion$block = block;
	}

	@Override
	public @Nullable BlockEntity crashcushion$block() {
		return crashcushion$block;
	}
}
