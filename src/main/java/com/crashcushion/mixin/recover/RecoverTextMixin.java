package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.FreezeGuard;
import net.minecraft.client.StringSplitter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// see FreezeGuard. Measuring text, for tooltips and lists with lots of lines
@Mixin(StringSplitter.class)
public abstract class RecoverTextMixin {
	@Inject(method = "stringWidth(Lnet/minecraft/util/FormattedCharSequence;)F", at = @At("HEAD"))
	private void crashcushion$check(CallbackInfoReturnable<Float> cir) {
		FreezeGuard.check();
	}
}
