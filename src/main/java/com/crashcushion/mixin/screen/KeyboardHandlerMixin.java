package com.crashcushion.mixin.screen;

import com.crashcushion.guard.network.HoldToLeave;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// see HoldToLeave
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
	@Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
	private void crashcushion$heldEscape(long window, int action, KeyEvent event, CallbackInfo ci) {
		boolean repeat = action != 0 && action != 1;
		if (repeat && event.isEscape() && HoldToLeave.ignoreRepeat()) ci.cancel();
	}
}
