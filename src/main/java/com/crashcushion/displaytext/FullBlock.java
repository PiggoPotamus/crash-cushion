package com.crashcushion.displaytext;

/** Added to vanilla's placed glyphs. */
public interface FullBlock {
	float SIZE = 8, ADVANCE = 9;

	/** true if this draws as one opaque white 8x8 square, tinted, with its corner at x, y */
	boolean displaytext$isFullBlock();

	float x();

	int color();

	/** Added to the baked glyph shared by all of those. */
	interface Baked {
		void displaytext$markSolid();

		boolean displaytext$isFullBlock();
	}
}
