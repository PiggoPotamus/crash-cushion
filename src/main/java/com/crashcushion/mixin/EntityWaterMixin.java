package com.crashcushion.mixin;

import com.crashcushion.guard.CrowdGuard;
import com.crashcushion.guard.EntityGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

// A slime can touch thousands of blocks of water. What's too much is left out in EntityFluidInteractionMixin.
@Mixin(Entity.class)
public abstract class EntityWaterMixin {
	@Shadow private Level level;
	@Shadow private AABB bb;

	@WrapMethod(method = "updateFluidInteraction")
	private boolean crashcushion$water(Operation<Boolean> original) {
		if (!level.isClientSide()) return original.call();
		long start = CrowdGuard.start();
		boolean touching = original.call();
		CrowdGuard.worked(start, EntityGuard.blocksInside(bb));
		return touching;
	}
}
