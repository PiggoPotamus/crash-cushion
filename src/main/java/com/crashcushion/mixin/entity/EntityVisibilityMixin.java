package com.crashcushion.mixin.entity;

import com.crashcushion.guard.DrawPass;
import com.crashcushion.guard.entity.EntityGuard;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Shaders ask this for the shadows. The main view is in LevelExtractorMixin.
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityVisibilityMixin {
	@ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
	private boolean crashcushion$entityBudget(boolean visible, Entity entity, Frustum frustum, double x, double y, double z) {
		return visible && (!DrawPass.shadows() || EntityGuard.draw(entity, entity.distanceToSqr(x, y, z)));
	}
}
