package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.PreeditEvent;
import org.spongepowered.asm.mixin.Mixin;

// Keys arrive before the frame starts, outside of everything else that can recover. See FreezeGuard
@Mixin(KeyboardHandler.class)
public abstract class RecoverKeyMixin {
	@WrapMethod(method = "keyPress")
	private void crashcushion$key(long window, int action, KeyEvent event, Operation<Void> original) {
		FreezeGuard.input(() -> original.call(window, action, event));
	}

	@WrapMethod(method = "textInput")
	private void crashcushion$text(long window, String text, Operation<Void> original) {
		FreezeGuard.input(() -> original.call(window, text));
	}

	@WrapMethod(method = "textEditing")
	private void crashcushion$editing(long window, PreeditEvent event, Operation<Void> original) {
		FreezeGuard.input(() -> original.call(window, event));
	}
}
