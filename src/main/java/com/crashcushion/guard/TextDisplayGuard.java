package com.crashcushion.guard;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Display;

// Layout runs once per display. Drawing spends a separate budget every frame.
public final class TextDisplayGuard {
	public interface Cost {
		boolean crashcushion$hasCache();

		int crashcushion$cost(Display.TextDisplay.CachedInfo info);
	}

	private static final NearestBudget LETTERS = new NearestBudget();
	private static long layoutLeft = Long.MAX_VALUE; // until the first frame

	private TextDisplayGuard() {}

	public static boolean on() {
		return Config.textDisplayGuard;
	}

	public static void newFrame() {
		layoutLeft = Config.textDisplayLayoutPerFrame;
		LETTERS.newFrame(Config.textDisplayLettersPerFrame);
		LETTERS.newPass();
	}

	public static void newPass() {
		LETTERS.newPass();
	}

	public static boolean mayLayOut() {
		return layoutLeft > 0;
	}

	public static void laidOut(int cost) {
		layoutLeft -= cost;
	}

	// true if a display this far away with this many letters may be drawn this frame
	public static boolean draw(double distanceSq, int letters) {
		if (LETTERS.draw(distanceSq, letters)) return true;
		skipped();
		return false;
	}

	public static void skipped() {
		Alert.TEXT_DISPLAY.hit();
	}

	// Normal text is drawn in order too on 26.1 and older. compat.gradle turns this on there.
	public static final boolean TEXT_IN_ORDER = false;

	// See-through text is drawn in order, so going from one texture to another and back is a draw call each time.
	// They take as long as 20 letters. Pictures have their own, and so does about every 256 big letters of a font.
	static int textureChanges(FormattedCharSequence line, Object[] last) {
		int[] cost = {0};
		Minecraft.getInstance().font.prepareText(line, 0, 0, -1, false, false, 0).visit(new Font.GlyphVisitor() {
			@Override
			public void acceptGlyph(TextRenderable.Styled glyph) {
				Object now = glyph.textureView();
				if (last[0] != null && last[0] != now) cost[0] += 20;
				last[0] = now;
			}
		});
		return cost[0];
	}

	// letters in a laid-out display; obfuscated ones cost more since each picks a glyph every frame
	public static int count(Display.TextDisplay.CachedInfo info, boolean seeThrough) {
		long[] n = {0};
		Object[] texture = {null};
		int weight = Config.textDisplayObfuscatedCost;
		for (Display.TextDisplay.CachedLine line : info.lines()) {
			line.contents().accept((pos, style, cp) -> {
				n[0] += style.isObfuscated() ? weight : 1;
				return true;
			});
			n[0]++;
			if (seeThrough || TEXT_IN_ORDER) n[0] += textureChanges(line.contents(), texture);
		}
		return (int) Math.min(n[0], Integer.MAX_VALUE);
	}
}
