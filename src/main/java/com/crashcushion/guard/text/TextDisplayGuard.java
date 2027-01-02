package com.crashcushion.guard.text;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.NearestBudget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Display;

// Splitting text into lines happens once per text display, drawing it every frame. Both have their own limit.
public final class TextDisplayGuard {
	static final int TEXTURE_CHANGE = 20; // drawing a letter from another texture than the one before costs as much as 20 letters
	private static final NearestBudget LETTERS = new NearestBudget();
	private static long layoutLeft = Long.MAX_VALUE; // until the first frame

	// Normal text is drawn in order too on 26.1 and older. compat.gradle turns this on there.
	public static final boolean TEXT_IN_ORDER = false;

	public interface Cost {
		boolean crashcushion$hasCache();

		int crashcushion$parts();

		// lay it out again if the settings changed, a blocked one may be allowed now
		void crashcushion$checkSettings();

		int crashcushion$cost(Display.TextDisplay.CachedInfo info);
	}

	private TextDisplayGuard() {}

	public static boolean on() {
		return Config.textDisplayGuard;
	}

	public static void newFrame() {
		layoutLeft = Config.textDisplayLayoutPerFrame;
		LETTERS.newFrame(Config.textDisplayLettersPerFrame);
		newPass();
	}

	public static void newPass() {
		LETTERS.newPass();
	}

	public static boolean mayLayOut() {
		if (layoutLeft > 0) return true;
		Alert.TEXT_DISPLAY.hit(Why.NEW_TEXT_DISPLAYS);
		return false;
	}

	public static void laidOut(int cost) {
		layoutLeft -= cost;
	}

	// true if a display this far away with this many letters may be drawn this frame
	public static boolean draw(double distanceSq, int letters) {
		if (LETTERS.draw(distanceSq, letters)) return true;
		Alert.TEXT_DISPLAY.hit(Why.ALL_TEXT_DISPLAYS);
		return false;
	}

	// See-through text is drawn in order, so going from one texture to another and back is a draw call each time.
	// They take as long as 20 letters. Each picture has its own texture, and big letters of a font need
	// a new one about every 256.
	public static int textureChanges(FormattedCharSequence line, Object[] last) {
		int[] cost = {0};
		Minecraft.getInstance().font.prepareText(line, 0, 0, -1, false, false, 0).visit(new Font.GlyphVisitor() {
			@Override
			public void acceptGlyph(TextRenderable.Styled glyph) {
				Object now = glyph.textureView();
				if (last[0] != null && last[0] != now) cost[0] += TEXTURE_CHANGE;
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
