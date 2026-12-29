package com.crashcushion.mixin;

import com.mojang.blaze3d.font.GlyphBitmap;
import com.mojang.blaze3d.font.GlyphInfo;
import net.minecraft.client.gui.font.GlyphStitcher;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GlyphStitcher.class)
public abstract class GlyphStitcherMixin {
	// These never fit, but vanilla makes a new texture to find out, and keeps it for every letter.
	@Inject(method = "stitch", at = @At("HEAD"), cancellable = true)
	private void crashcushion$tooBig(GlyphInfo info, GlyphBitmap glyph, CallbackInfoReturnable<BakedSheetGlyph> cir) {
		if (glyph.getPixelWidth() > 256 || glyph.getPixelHeight() > 256) cir.setReturnValue(null);
	}
}
