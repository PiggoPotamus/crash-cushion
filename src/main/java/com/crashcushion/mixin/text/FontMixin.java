package com.crashcushion.mixin.text;

import com.crashcushion.guard.text.GlyphGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Reuse glyphs of the same width to reduce font texture switches.
@Mixin(Font.class)
public abstract class FontMixin {
	@WrapOperation(
		method = "getGlyph",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GlyphSource;getRandomGlyph(Lnet/minecraft/util/RandomSource;I)Lnet/minecraft/client/gui/font/glyphs/BakedGlyph;"
		)
	)
	private BakedGlyph crashcushion$scrambleBudget(GlyphSource source, RandomSource random, int width, Operation<BakedGlyph> original) {
		return GlyphGuard.pick(source, random, width, () -> original.call(source, random, width));
	}
}
