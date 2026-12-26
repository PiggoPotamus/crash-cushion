package com.crashcushion.guard;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import net.minecraft.world.entity.Display;

// Layout runs once per display. Drawing spends a separate budget every frame.
public final class TextDisplayGuard {
	public interface Cost {
		boolean crashcushion$hasCache();

		int crashcushion$cost(Display.TextDisplay.CachedInfo info);
	}

	private static final NearestBudget LETTERS = new NearestBudget();
	private static long layoutLeft;

	private TextDisplayGuard() {}

	public static boolean on() {
		return Config.textDisplayGuard;
	}

	public static void newFrame() {
		layoutLeft = Config.textDisplayLayoutPerFrame;
		LETTERS.newFrame(Config.textDisplayLettersPerFrame);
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

	// letters in a laid-out display; obfuscated ones cost more since each picks a glyph every frame
	public static int count(Display.TextDisplay.CachedInfo info) {
		long[] n = {0};
		int weight = Config.textDisplayObfuscatedCost;
		for (Display.TextDisplay.CachedLine line : info.lines()) {
			line.contents().accept((pos, style, cp) -> {
				n[0] += style.isObfuscated() ? weight : 1;
				return true;
			});
			n[0]++;
		}
		return (int) Math.min(n[0], Integer.MAX_VALUE);
	}
}
