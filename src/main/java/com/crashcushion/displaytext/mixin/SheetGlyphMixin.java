package com.crashcushion.displaytext.mixin;

import com.crashcushion.displaytext.FullBlock;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BakedSheetGlyph.class)
public class SheetGlyphMixin implements FullBlock.Baked {
	@Shadow @Final private float left;
	@Shadow @Final private float right;
	@Shadow @Final private float up;
	@Shadow @Final private float down;
	@Unique private boolean displaytext$solid;

	@Override
	public void displaytext$markSolid() {
		displaytext$solid = true;
	}

	@Override
	public boolean displaytext$isFullBlock() {
		return displaytext$solid && left == 0 && up == 0 && right == FullBlock.SIZE && down == FullBlock.SIZE;
	}
}
