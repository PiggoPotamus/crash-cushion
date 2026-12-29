package com.crashcushion.mixin;

import com.crashcushion.guard.CrowdGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// Each bell that rings makes its own list of all mobs nearby, and looks through it every tick for raiders.
@Mixin(BellBlockEntity.class)
public abstract class BellMixin {
	@Shadow private long lastRingTimestamp;

	@WrapOperation(method = "updateEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
	private List<LivingEntity> crashcushion$find(Level level, Class<LivingEntity> type, AABB box, Operation<List<LivingEntity>> original) {
		if (!level.isClientSide()) return original.call(level, type, box);
		if (CrowdGuard.skip(null, 0)) {
			this.lastRingTimestamp = level.getGameTime() - 61; // look again the next time it rings
			return List.of();
		}
		long start = CrowdGuard.start();
		List<LivingEntity> found = original.call(level, type, box);
		CrowdGuard.worked(start, 0);
		return found;
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/BellBlockEntity;areRaidersNearby(Lnet/minecraft/core/BlockPos;Ljava/util/List;)Z"))
	private static boolean crashcushion$look(BlockPos pos, List<LivingEntity> mobs, Operation<Boolean> original, Level level) {
		if (!level.isClientSide()) return original.call(pos, mobs);
		if (CrowdGuard.skip(null, mobs.size())) return false;
		long start = CrowdGuard.start();
		boolean found = original.call(pos, mobs);
		CrowdGuard.worked(start, mobs.size());
		return found;
	}

	@WrapMethod(method = "showBellParticles")
	private static void crashcushion$particles(Level level, BlockPos pos, List<LivingEntity> mobs, Operation<Void> original) {
		if (CrowdGuard.skip(null, mobs.size())) return;
		long start = CrowdGuard.start();
		original.call(level, pos, mobs);
		CrowdGuard.worked(start, mobs.size());
	}
}
