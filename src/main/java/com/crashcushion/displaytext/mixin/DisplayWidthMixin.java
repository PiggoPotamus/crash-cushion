package com.crashcushion.displaytext.mixin;

import com.crashcushion.displaytext.DisplayText;
import net.minecraft.client.StringSplitter;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Other mods ask how wide every drawn text is, and this one would go through all of its letters each time.
@Mixin(StringSplitter.class)
public abstract class DisplayWidthMixin {
	@Inject(method = "stringWidth(Lnet/minecraft/util/FormattedCharSequence;)F", at = @At("HEAD"), cancellable = true)
	private void crashcushion$displayWidth(FormattedCharSequence text, CallbackInfoReturnable<Float> cir) {
		if (text instanceof DisplayText display) cir.setReturnValue((float) display.info().width());
	}
}
