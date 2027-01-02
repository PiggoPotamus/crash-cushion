package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.FreezeGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// see FreezeGuard
@Mixin(targets = "net.minecraft.client.gui.Font$PreparedTextBuilder")
public abstract class RecoverLetterMixin {
	@Inject(method = "accept(ILnet/minecraft/network/chat/Style;I)Z", at = @At("HEAD"))
	private void crashcushion$check(CallbackInfoReturnable<Boolean> cir) {
		FreezeGuard.check();
	}
}
