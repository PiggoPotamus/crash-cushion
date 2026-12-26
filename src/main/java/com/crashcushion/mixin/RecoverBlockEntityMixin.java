package com.crashcushion.mixin;

import com.crashcushion.guard.FreezeGuard;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// see FreezeGuard
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class RecoverBlockEntityMixin {
	@Inject(method = "tryExtractRenderState", at = @At("HEAD"))
	private void crashcushion$check(CallbackInfoReturnable<Object> cir) {
		FreezeGuard.check();
	}

	@Inject(method = "submit", at = @At("HEAD"))
	private void crashcushion$check1(CallbackInfo ci) {
		FreezeGuard.check();
	}
}
