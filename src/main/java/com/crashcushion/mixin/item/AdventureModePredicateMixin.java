package com.crashcushion.mixin.item;

import com.crashcushion.CrashCushion;
import com.crashcushion.config.Config;
import com.crashcushion.guard.item.PredicateGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.item.AdventureModePredicate;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

// see PredicateGuard
@Mixin(AdventureModePredicate.class)
public abstract class AdventureModePredicateMixin {
	@WrapMethod(method = "test")
	private boolean crashcushion$limit(BlockInWorld block, Operation<Boolean> original) {
		if (!PredicateGuard.begin()) return original.call(block);
		try {
			return original.call(block);
		} finally {
			PredicateGuard.end();
		}
	}

	// Vanilla saves the same block twice each frame and compares the two.
	@WrapMethod(method = "areSameBlocks")
	private static boolean crashcushion$sameOne(BlockInWorld block, @Nullable BlockInWorld last, boolean withData,
			Operation<Boolean> original) {
		if (withData && Config.itemFixes && CrashCushion.onClientThread() && last != null && block.getState() == last.getState()
			&& block.getEntity() == last.getEntity()) return true;
		return original.call(block, last, withData);
	}
}
