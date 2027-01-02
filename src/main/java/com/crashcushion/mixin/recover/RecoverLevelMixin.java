package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.Broken;
import com.crashcushion.guard.recover.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// see FreezeGuard
@Mixin(Level.class)
public abstract class RecoverLevelMixin {
	@Shadow public abstract boolean isClientSide();
	@Shadow public abstract void removeBlockEntity(BlockPos pos);

	// Nearly every loop through the world asks for blocks. This doesn't change anything, it's just cheaper than an Inject.
	@ModifyVariable(method = "getBlockState", at = @At("HEAD"), argsOnly = true)
	private BlockPos crashcushion$check(BlockPos pos) {
		FreezeGuard.check();
		return pos;
	}

	@WrapOperation(
		method = "tickBlockEntities",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/TickingBlockEntity;tick()V")
	)
	private void crashcushion$tick(TickingBlockEntity ticker, Operation<Void> original) {
		if (!isClientSide()) {
			original.call(ticker);
			return;
		}
		FreezeGuard.game(() -> {
			if ((Object) this instanceof ClientLevel level) Broken.nameBlockEntity(level, ticker.getPos());
			removeBlockEntity(ticker.getPos());
			return ticker.isRemoved();
		}, () -> original.call(ticker));
	}
}
