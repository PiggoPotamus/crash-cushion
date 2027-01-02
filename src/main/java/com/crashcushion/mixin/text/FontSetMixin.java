package com.crashcushion.mixin.text;

import com.crashcushion.guard.text.GlyphGuard;
import com.crashcushion.guard.text.TextGuard;
import net.minecraft.client.gui.font.FontSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FontSet.class)
public abstract class FontSetMixin {
	@Inject(method = "resetTextures", at = @At("HEAD"))
	private void crashcushion$forgetGlyphs(CallbackInfo ci) {
		GlyphGuard.clear();
		TextGuard.fontsChanged();
	}
}
