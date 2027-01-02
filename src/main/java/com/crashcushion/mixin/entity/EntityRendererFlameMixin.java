package com.crashcushion.mixin.entity;

import com.crashcushion.guard.entity.EntitySize;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Flames are stacked until they reach the top of the entity, and each one is about as tall as the
// entity is wide. An interaction entity can be any size, so the stack can go on forever.
@Mixin(EntityRenderer.class)
public abstract class EntityRendererFlameMixin {
	@WrapOperation(
		method = "extractRenderState",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;displayFireAnimation()Z")
	)
	private boolean crashcushion$thinEntity(Entity entity, Operation<Boolean> original) {
		return original.call(entity) && !EntitySize.tooThinForFire(entity.getBbWidth(), entity.getBbHeight());
	}
}
