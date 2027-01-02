package com.crashcushion.mixin.block;

import com.crashcushion.config.Config;
import com.crashcushion.guard.block.BlockEntityGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CommandBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CommandBlock.class)
public abstract class CommandBlockMixin {
	@WrapOperation(
		method = "useWithoutItem",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"
		)
	)
	private BlockEntity crashcushion$edit(Level level, BlockPos pos, Operation<BlockEntity> original) {
		if (!level.isClientSide() || !Config.blockEntityGuard) return original.call(level, pos);
		BlockEntityGuard.beginEdit(level, pos);
		try {
			return original.call(level, pos);
		} finally {
			BlockEntityGuard.endLookup();
		}
	}
}
