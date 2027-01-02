package com.crashcushion.displaytext;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Display.TextDisplay;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

/** The finished quads of a text display in text coordinates. Position, light and opacity are applied while drawing. */
final class TextMesh {
	private static final Matrix4fc IDENTITY = new Matrix4f();

	/** lines that can look different every frame, so vanilla lays them out each time */
	final int[] liveLines;
	/** null once it hasn't been drawn for a while. The bounds stay, so it can still be skipped off screen. */
	private @Nullable List<QuadList> parts = new ArrayList<>();
	long lastDrawn;
	/** null if something in it could be any size */
	final @Nullable TextBounds bounds;

	private final TextDisplay.CachedInfo info;
	private final TextDisplay.Align align;
	private final boolean shadow;
	private final Font.DisplayMode mode;
	private final boolean merge;
	private final boolean hasBlocks;
	private final int fontVersion = FontVersion.current;

	TextMesh(Font font, DisplayText text, Font.DisplayMode mode, boolean merge) {
		this.info = text.info();
		this.align = text.align();
		this.shadow = text.shadow();
		this.mode = mode;
		this.merge = merge;

		List<TextRenderable> glyphs = new ArrayList<>();
		BlockGrid grid = new BlockGrid(info.lines().size());
		IntArrayList live = new IntArrayList();
		for (int i = 0; i < info.lines().size(); i++) {
			FormattedCharSequence line = info.lines().get(i).contents();
			grid.startLine();
			if (isLive(line)) {
				live.add(i);
				continue;
			}
			font.prepareText(line, text.lineX(i), i * DisplayText.LINE_HEIGHT, -1, shadow, false, 0).visit(new Font.GlyphVisitor() {
				@Override
				public void acceptRenderable(TextRenderable glyph) {
					if (glyph instanceof FullBlock block && block.displaytext$isFullBlock()) {
						grid.add(block.x(), block.color(), glyphs.size());
					}
					glyphs.add(glyph);
				}
			});
		}
		this.liveLines = live.toIntArray();
		this.hasBlocks = !grid.isEmpty();

		if (merge && hasBlocks) {
			grid.merge(glyphs);
		}
		int next = 0;
		for (int i = 0; i < glyphs.size(); i++) {
			int cell = next < grid.size() && grid.glyph(next) == i ? next++ : -1;
			if (cell >= 0 && grid.isMerged(cell)) {
				if (!grid.isCovered(cell)) {
					grid.addQuad(cell, part(BlockTile.renderType(mode)));
				}
				continue;
			}
			TextRenderable glyph = glyphs.get(i);
			glyph.render(IDENTITY, part(glyph.renderType(mode)), 0, false);
		}
		for (QuadList part : parts) {
			part.trim();
		}
		this.bounds = findBounds(text);
	}

	private @Nullable TextBounds findBounds(DisplayText text) {
		TextBounds bounds = new TextBounds();
		// the background, which vanilla draws by itself
		bounds.add(-1, -1, 0);
		bounds.add(info.width(), height(), 0);
		for (QuadList part : parts) {
			part.addTo(bounds);
		}
		for (int line : liveLines) {
			TextDisplay.CachedLine content = info.lines().get(line);
			if (!VanillaFont.usedBy(content.contents())) {
				return null;
			}
			float x = text.lineX(line), y = line * DisplayText.LINE_HEIGHT;
			bounds.add(x - VanillaFont.OVERHANG, y - VanillaFont.OVERHANG, -1);
			bounds.add(x + content.width() + VanillaFont.OVERHANG, y + DisplayText.LINE_HEIGHT + VanillaFont.OVERHANG, 1);
		}
		return bounds;
	}

	int width() {
		return info.width();
	}

	int height() {
		return info.lines().size() * DisplayText.LINE_HEIGHT - 1;
	}

	boolean isFor(TextDisplay.@Nullable CachedInfo info, TextDisplay.Align align, boolean shadow) {
		return this.info == info && this.align == align && this.shadow == shadow && fontVersion == FontVersion.current;
	}

	/** Obfuscated text is random, and only these two kinds of font are known to never change by themselves (player heads load late). */
	private static boolean isLive(FormattedCharSequence line) {
		return !line.accept((position, style, codepoint) -> !style.isObfuscated()
				&& (style.getFont() instanceof FontDescription.Resource || style.getFont() instanceof FontDescription.AtlasSprite));
	}

	private QuadList part(RenderType type) {
		// see-through text has no depth, so there the order of the quads has to stay
		int oldest = mode == Font.DisplayMode.SEE_THROUGH ? Math.max(0, parts.size() - 1) : 0;
		for (int i = parts.size() - 1; i >= oldest; i--) {
			if (parts.get(i).type == type) {
				return parts.get(i);
			}
		}
		QuadList part = new QuadList(type);
		parts.add(part);
		return part;
	}

	boolean fits(DisplayText text, Font.DisplayMode mode, boolean merge) {
		return parts != null && isFor(text.info(), text.align(), text.shadow()) && this.mode == mode && (this.merge == merge || !hasBlocks);
	}

	void forgetQuads() {
		parts = null;
	}

	void draw(Font.GlyphVisitor target, int opacity) {
		for (QuadList part : parts) {
			target.acceptRenderable(new PreparedPart(part, opacity));
		}
	}
}
