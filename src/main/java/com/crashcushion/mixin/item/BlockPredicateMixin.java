package com.crashcushion.mixin.item;

import com.crashcushion.guard.item.PredicateGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.advancements.predicates.BlockPredicate;
import net.minecraft.advancements.predicates.NbtPredicate;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

// An item can have thousands of these, and each one saves the block again.
@Mixin(BlockPredicate.class)
public abstract class BlockPredicateMixin {
	@WrapMethod(method = "matchesBlockEntityData")
	private static boolean crashcushion$saveOnce(LevelReader level, @Nullable BlockEntity block, NbtPredicate data,
			Operation<Boolean> original) {
		if (block == null || !PredicateGuard.looking()) return original.call(level, block, data);
		return data.matches(PredicateGuard.saved(block, level.registryAccess()));
	}
}
