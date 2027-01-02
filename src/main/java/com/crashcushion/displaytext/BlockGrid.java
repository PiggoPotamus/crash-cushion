package com.crashcushion.displaytext;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.List;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.util.Mth;

/** Finds rectangles of touching full blocks with the same colour. */
final class BlockGrid {
	/** fog is calculated per vertex, so bigger quads would look different */
	private static final int MAX = 16;
	private static final byte COVERED = -1;

	// one entry per block, sorted by line and then x
	private final FloatArrayList xs = new FloatArrayList();
	private final IntArrayList colors = new IntArrayList();
	private final IntArrayList glyphs = new IntArrayList();
	private final IntArrayList lineStarts;
	private int line = -1;
	private int quadLine;

	// how many blocks the rectangle starting at this one covers. 0 wide: not decided yet
	private byte[] widths;
	private byte[] heights;

	BlockGrid(int lines) {
		lineStarts = new IntArrayList(lines + 1);
	}

	void startLine() {
		line++;
		lineStarts.add(size());
	}

	void add(float x, int color, int glyph) {
		// fonts can move backwards, those blocks are left alone
		if (size() > lineStarts.getInt(line) && x < xs.getFloat(size() - 1) + FullBlock.SIZE) {
			return;
		}
		xs.add(x);
		colors.add(color);
		glyphs.add(glyph);
	}

	boolean isEmpty() {
		return xs.isEmpty();
	}

	int size() {
		return xs.size();
	}

	int glyph(int cell) {
		return glyphs.getInt(cell);
	}

	/** true if the block is part of a rectangle, false if it should be drawn normally */
	boolean isMerged(int cell) {
		return widths != null && (widths[cell] != 1 || heights[cell] != 1);
	}

	/** true if the rectangle of another block is drawn over this one */
	boolean isCovered(int cell) {
		return widths[cell] == COVERED;
	}

	void merge(List<TextRenderable> all) {
		widths = new byte[size()];
		heights = new byte[size()];
		lineStarts.add(size());
		int next = 0;
		for (int i = 0; i < all.size(); i++) {
			if (next < size() && glyphs.getInt(next) == i) {
				next++;
			} else {
				leaveAlone(all.get(i));
			}
		}

		for (int row = 0; row <= line; row++) {
			for (int cell = lineStarts.getInt(row); cell < lineStarts.getInt(row + 1); cell++) {
				if (widths[cell] == 0) {
					grow(cell, row);
				}
			}
		}
	}

	private void grow(int cell, int row) {
		float x = xs.getFloat(cell);
		int color = colors.getInt(cell);
		// rectangles end at fixed columns, otherwise rows that start in different places never line up
		int column = Mth.floor(x / (MAX * FullBlock.ADVANCE));
		int width = 1;
		while (width < MAX && isFree(cell + width, row, x + width * FullBlock.ADVANCE, color)
				&& Mth.floor(xs.getFloat(cell + width) / (MAX * FullBlock.ADVANCE)) == column) {
			width++;
		}

		int height = 1;
		for (; height < MAX && row + height <= line; height++) {
			int other = find(row + height, x);
			int matching = 0;
			while (matching < width && isFree(other + matching, row + height, x + matching * FullBlock.ADVANCE, color)) {
				matching++;
			}
			if (matching < width) {
				break;
			}
			for (int i = 0; i < width; i++) {
				widths[other + i] = COVERED;
			}
		}
		for (int i = 1; i < width; i++) {
			widths[cell + i] = COVERED;
		}
		widths[cell] = (byte) width;
		heights[cell] = (byte) height;
	}

	private boolean isFree(int cell, int row, float x, int color) {
		return cell < lineStarts.getInt(row + 1) && widths[cell] == 0 && xs.getFloat(cell) == x && colors.getInt(cell) == color;
	}

	/** first block in the row that starts at x or later */
	private int find(int row, float x) {
		int low = lineStarts.getInt(row), high = lineStarts.getInt(row + 1);
		while (low < high) {
			int middle = (low + high) >>> 1;
			if (xs.getFloat(middle) < x) {
				low = middle + 1;
			} else {
				high = middle;
			}
		}
		return low;
	}

	/** Blocks that something else is drawn over (slanted letters, strikethrough) keep their own quad and place in the order. */
	private void leaveAlone(TextRenderable glyph) {
		int first = Math.max(0, Mth.floor(glyph.top() / DisplayText.LINE_HEIGHT));
		for (int row = first; row <= line && row * DisplayText.LINE_HEIGHT < glyph.bottom(); row++) {
			if (row * DisplayText.LINE_HEIGHT + FullBlock.SIZE <= glyph.top()) {
				continue;
			}
			int cell = find(row, Math.nextUp(glyph.left() - FullBlock.SIZE));
			while (cell < lineStarts.getInt(row + 1) && xs.getFloat(cell) < glyph.right()) {
				widths[cell] = heights[cell] = 1;
				cell++;
			}
		}
	}

	/** Adds the rectangle that starts at this block. Call in order. */
	void addQuad(int cell, QuadList target) {
		while (lineStarts.getInt(quadLine + 1) <= cell) {
			quadLine++;
		}
		BlockTile.add(target, xs.getFloat(cell), quadLine * DisplayText.LINE_HEIGHT, widths[cell], heights[cell], colors.getInt(cell));
	}
}
