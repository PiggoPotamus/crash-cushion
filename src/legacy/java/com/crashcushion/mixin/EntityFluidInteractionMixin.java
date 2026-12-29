package com.crashcushion.mixin;

import com.crashcushion.guard.CrowdGuard;
import com.crashcushion.guard.EntityGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;

// MC-305468, see the one for newer versions. Here it's twice, for water and for lava, and also without any water around.
@Mixin(Entity.class)
public abstract class EntityFluidInteractionMixin {
	@WrapMethod(method = "updateFluidHeightAndDoFluidPushing")
	private boolean crashcushion$skipHuge(TagKey<Fluid> fluid, double speed, Operation<Boolean> original) {
		Entity entity = (Entity) (Object) this;
		if (!entity.level().isClientSide()) return original.call(fluid, speed);
		AABB box = entity.getBoundingBox();
		double blocks = EntityGuard.blocksInside(box);
		if (EntityGuard.isHuge(box) || CrowdGuard.skip(entity, blocks)) return false;
		long start = CrowdGuard.start();
		boolean touching = original.call(fluid, speed);
		CrowdGuard.worked(start, blocks);
		return touching;
	}
}
