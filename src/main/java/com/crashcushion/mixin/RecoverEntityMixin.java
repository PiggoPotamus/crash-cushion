package com.crashcushion.mixin;

import com.crashcushion.guard.FreezeGuard;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// see FreezeGuard
@Mixin(EntityRenderDispatcher.class)
public abstract class RecoverEntityMixin {
	@Inject(method = "extractEntity", at = @At("HEAD"))
	private void crashcushion$check(CallbackInfoReturnable<Object> cir) {
		FreezeGuard.check();
	}

	@Inject(method = "submit", at = @At("HEAD"))
	private void crashcushion$check1(CallbackInfo ci) {
		FreezeGuard.check();
	}
}
