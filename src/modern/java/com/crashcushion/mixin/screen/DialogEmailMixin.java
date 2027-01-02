package com.crashcushion.mixin.screen;

import com.crashcushion.config.Config;
import com.crashcushion.guard.screen.EmailCheck;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.Predicate;
import net.minecraft.client.gui.screens.dialog.input.InputControlHandlers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 26.4 warns about typing your e-mail address into a dialog, and looks for one after every key.
@Mixin(InputControlHandlers.class)
public abstract class DialogEmailMixin {
	@WrapOperation(
		method = "checkForSignsOfPII",
		at = @At(value = "INVOKE", target = "Ljava/util/function/Predicate;test(Ljava/lang/Object;)Z")
	)
	private static boolean crashcushion$quickly(Predicate<String> pattern, Object text, Operation<Boolean> original) {
		return Config.vanillaCrashFixes && text instanceof String typed ? EmailCheck.find(typed) : original.call(pattern, text);
	}
}
