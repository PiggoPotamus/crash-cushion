package com.crashcushion.displaytext.mixin;

import com.crashcushion.displaytext.FullBlock;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "net.minecraft.client.gui.font.glyphs.BakedSheetGlyph$GlyphInstance")
public abstract class GlyphInstanceMixin implements FullBlock {
	@Shadow @Final private BakedSheetGlyph glyph;
	@Shadow @Final private Style style;
	@Shadow @Final private int shadowColor;

	@Override @Shadow public abstract float x();
	@Override @Shadow public abstract int color();

	@Override
	public boolean displaytext$isFullBlock() {
		return shadowColor == 0 && (Object) glyph instanceof FullBlock.Baked baked && baked.displaytext$isFullBlock()
			&& !style.isBold() && !style.isItalic();
	}
}
