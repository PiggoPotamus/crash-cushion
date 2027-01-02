package com.crashcushion.mixin.entity;

import com.crashcushion.guard.entity.CrowdGuard;
import com.crashcushion.guard.entity.EntityGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityFluidInteraction;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// MC-305468: every entity looks at every block it touches for water, each tick. A slime or phantom with
// a huge size and scale is thousands of blocks wide. The client only needs this for swimming looks.
@Mixin(EntityFluidInteraction.class)
public abstract class EntityFluidInteractionMixin {
	@WrapOperation(
		method = "update",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getFluidInteractionBox()Lnet/minecraft/world/phys/AABB;")
	)
	private @Nullable AABB crashcushion$skipHuge(Entity entity, Operation<AABB> original) {
		AABB box = original.call(entity);
		boolean huge = box != null && entity.level().isClientSide()
			&& (EntityGuard.isHuge(box) || CrowdGuard.skip(entity, EntityGuard.blocksInside(box)));
		return huge ? null : box;
	}
}
