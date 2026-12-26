package com.crashcushion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.crashcushion.guard.BannerGuard;
import com.crashcushion.guard.BlockEntityGuard;
import com.crashcushion.guard.EntityGuard;
import com.crashcushion.guard.ShadowGuard;
import com.crashcushion.guard.TextDisplayGuard;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// the main view gets the full block entity budget even if a shader's shadow pass already used some
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
	@ModifyReturnValue(method = "isEntityVisible", at = @At("RETURN"))
	private boolean crashcushion$entityBudget(boolean visible, Entity entity, Frustum frustum, double x, double y, double z, float partialTicks, long fadeDuration) {
		return visible && EntityGuard.draw(entity, entity.distanceToSqr(x, y, z));
	}

	@Inject(method = "extract", at = @At("HEAD"))
	private void crashcushion$resetBudget(CallbackInfo ci) {
		BlockEntityGuard.newPass();
		BannerGuard.newPass();
		EntityGuard.newPass();
		TextDisplayGuard.newPass();
		ShadowGuard.newPass();
	}
}
