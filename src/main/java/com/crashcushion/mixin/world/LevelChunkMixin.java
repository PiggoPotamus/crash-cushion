package com.crashcushion.mixin.world;

import com.crashcushion.guard.block.BlockEntityGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Total block entity cap on the client. Every block entity goes through setBlockEntity, whether it
// came from a chunk packet or from blocks placed later (a /fill of bells), so the count is kept here.
@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {
	@Shadow
	private void removeBlockEntityTicker(BlockPos pos) {}

	// One that has to wait gets no ticker. An old one left in the chunk would never tick again once the block is shown.
	@Inject(
		method = "addAndRegisterBlockEntity",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/chunk/LevelChunk;setBlockEntity(Lnet/minecraft/world/level/block/entity/BlockEntity;)V",
			shift = At.Shift.AFTER
		),
		cancellable = true
	)
	private void crashcushion$noTicker(BlockEntity blockEntity, CallbackInfo ci) {
		if (!((LevelChunk) (Object) this).getLevel().isClientSide() || !blockEntity.isRemoved()) return;
		removeBlockEntityTicker(blockEntity.getBlockPos());
		ci.cancel();
	}

	// An update of a parked block must update the same instance. A new
	// empty entity here would silently lose the sign text or other data.
	@WrapOperation(
		method = "getBlockEntity(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/chunk/LevelChunk$EntityCreationType;)Lnet/minecraft/world/level/block/entity/BlockEntity;",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/chunk/LevelChunk;createBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"
		)
	)
	private BlockEntity crashcushion$reuse(LevelChunk chunk, BlockPos pos, Operation<BlockEntity> original) {
		if (chunk.getLevel().isClientSide()) {
			BlockEntity parked = BlockEntityGuard.parked(chunk.getLevel(), pos);
			if (parked != null && parked.getType().isValid(chunk.getBlockState(pos))) return parked;
		}
		return original.call(chunk, pos);
	}

	@WrapOperation(
		method = "setBlockEntity",
		at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")
	)
	private Object crashcushion$capTotal(Map<BlockPos, BlockEntity> map, Object pos, Object blockEntity, Operation<Object> original) {
		LevelChunk self = (LevelChunk) (Object) this;
		if (!self.getLevel().isClientSide()) return original.call(map, pos, blockEntity);
		BlockEntity previous = map.get(pos);
		if (previous == blockEntity) return original.call(map, pos, blockEntity);
		if (previous != null) BlockEntityGuard.removed(self.getLevel(), previous);
		if (!BlockEntityGuard.allowNew(self.getLevel(), (BlockEntity) blockEntity)) {
			((BlockEntity) blockEntity).setRemoved(); // so its ticker drops it too
			return map.remove(pos);
		}
		return original.call(map, pos, blockEntity);
	}

	@WrapOperation(
		method = "removeBlockEntity",
		at = @At(value = "INVOKE", target = "Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;")
	)
	private Object crashcushion$countRemove(Map<BlockPos, BlockEntity> map, Object pos, Operation<Object> original) {
		LevelChunk self = (LevelChunk) (Object) this;
		if (!self.getLevel().isClientSide()) return original.call(map, pos);
		BlockEntityGuard.forget(self.getLevel(), (BlockPos) pos);
		Object removed = original.call(map, pos);
		if (removed != null) BlockEntityGuard.removed(self.getLevel(), (BlockEntity) removed);
		return removed;
	}

	@Inject(method = "clearAllBlockEntities", at = @At("HEAD"))
	private void crashcushion$countClear(CallbackInfo ci) {
		LevelChunk self = (LevelChunk) (Object) this;
		if (self.getLevel().isClientSide()) BlockEntityGuard.unload(self);
	}
}
