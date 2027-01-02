package com.crashcushion.displaytext;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.world.entity.Display.TextDisplay;

/**
 * All lines of one text display, submitted as if they were one line of text.
 * That way vanilla still picks the phase and the order it is drawn in.
 */
public record DisplayText(TextCache cache, TextDisplay.CachedInfo info, TextDisplay.Align align,
	boolean shadow) implements FormattedCharSequence {
	static final int LINE_HEIGHT = 10;
	/** set once text goes through the mixin that knows this class. If another mod replaced that part, vanilla draws the lines. */
	public static boolean drawsPrepared;

	/** without the font mixins nothing would notice that the glyphs are gone */
	public static boolean canDraw() {
		return drawsPrepared && FontVersion.current > 0;
	}

	public void draw(Font font, TextFeatureRenderer.GlyphRenderer target, int color) {
		int opacity = ARGB.alpha(color);
		Font.DisplayMode mode = target.displayMode;
		// faded quads are sorted and blended one by one unless improved transparency is on, so there they have to stay the same quads
		boolean merge = opacity == 255 || Minecraft.getInstance().gameRenderer.useImprovedTransparency();

		TextMesh mesh = cache.mesh;
		if (mesh == null || !mesh.fits(this, mode, merge)) {
			if (mesh != null) KeptMeshes.release(mesh);
			mesh = cache.mesh = new TextMesh(font, this, mode, merge);
			KeptMeshes.add(mesh);
		}
		mesh.lastDrawn = System.currentTimeMillis();
		mesh.draw(target, opacity);

		for (int line : mesh.liveLines) {
			font.prepareText(info.lines().get(line).contents(), lineX(line), line * LINE_HEIGHT, color, shadow, false, 0).visit(target);
		}
	}

	float lineX(int line) {
		int width = info.lines().get(line).width();
		return switch (align) {
			case LEFT -> 0;
			case RIGHT -> info.width() - width;
			case CENTER -> info.width() / 2F - width / 2F;
		};
	}

	/** Only used if another mod reads submitted text by itself. */
	@Override
	public boolean accept(FormattedCharSink sink) {
		for (TextDisplay.CachedLine line : info.lines()) {
			if (!line.contents().accept(sink)) {
				return false;
			}
		}
		return true;
	}
}
