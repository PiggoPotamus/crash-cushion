package com.crashcushion.mixin;

import com.crashcushion.Config;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.font.GlyphBitmap;
import com.mojang.blaze3d.font.GlyphInfo;
import java.util.Arrays;
import net.minecraft.client.gui.font.FontTexture;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

// Every new letter tries all font textures so far, and looks through every letter in them to find out they're
// full. Text with all of Unicode froze the game for that. They never empty, so if a letter didn't fit, neither
// will another one that's at least as big.
@Mixin(FontTexture.class)
public abstract class FontTextureMixin {
	@Unique private static final int crashcushion$SIZE = 256;

	@Shadow @Final private boolean colored;

	// for each width, the lowest letter that didn't fit
	@Unique private final int[] crashcushion$tooHigh = new int[crashcushion$SIZE + 1];

	@WrapMethod(method = "add")
	private BakedSheetGlyph crashcushion$skipFull(GlyphInfo info, GlyphBitmap glyph, Operation<BakedSheetGlyph> original) {
		int width = glyph.getPixelWidth();
		int height = glyph.getPixelHeight();
		if (!Config.vanillaCrashFixes || glyph.isColored() != colored || width < 0 || width > crashcushion$SIZE || height <= 0) return original.call(info, glyph);
		if (crashcushion$tooHigh[0] == 0) Arrays.fill(crashcushion$tooHigh, Integer.MAX_VALUE);
		if (height >= crashcushion$tooHigh[width]) return null;

		BakedSheetGlyph added = original.call(info, glyph);
		if (added == null) {
			for (int i = width; i <= crashcushion$SIZE; i++) crashcushion$tooHigh[i] = Math.min(crashcushion$tooHigh[i], height);
		}
		return added;
	}
}
