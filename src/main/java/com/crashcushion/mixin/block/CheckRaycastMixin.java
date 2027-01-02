package com.crashcushion.mixin.block;

import com.crashcushion.guard.recover.FreezeGuard;
import net.minecraft.world.level.ClipContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// see FreezeGuard. Runs for every block along a line of sight
@Mixin(ClipContext.class)
public abstract class CheckRaycastMixin {
	@Inject(method = "getBlockShape", at = @At("HEAD"))
	private void crashcushion$check(CallbackInfoReturnable<Object> cir) {
		FreezeGuard.check();
	}
}
