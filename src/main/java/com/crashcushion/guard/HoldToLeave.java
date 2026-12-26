package com.crashcushion.guard;

import com.crashcushion.Config;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.resources.language.I18n;

// Holding Esc always leaves, also when screens are forced open or shut before you can click anything.
// It looks at the key itself, so it doesn't matter which screen would get it.
public final class HoldToLeave {
	private static final long HOLD_NANOS = 3_000_000_000L;
	private static final long SHOW_NANOS = 1_000_000_000L;
	// a frame that takes longer counts as this much, nobody knows if the key was down all that time
	private static final long MAX_FRAME_NANOS = 1_000_000_000L;
	private static final int COLOR = 0xFFFFAA00;

	private static long held;
	private static long lastFrame;
	private static boolean done; // until the key is let go

	private HoldToLeave() {}

	static void newFrame(Minecraft mc) {
		long now = System.nanoTime();
		long passed = Math.min(now - lastFrame, MAX_FRAME_NANOS);
		lastFrame = now;
		if (!Config.holdEscToLeave || !mc.isWindowActive() || !InputConstants.isKeyDown(InputConstants.KEY_ESCAPE)) {
			held = 0;
			done = false;
			return;
		}
		if (mc.gui.screen() instanceof TitleScreen || mc.gui.screen() instanceof JoinMultiplayerScreen) held = 0;
		// it keeps counting while a server sends you to the next one
		if (done || mc.level == null && held == 0) return;
		held += held == 0 ? 1 : passed;
		if (held < HOLD_NANOS || mc.level == null) return;
		held = 0;
		done = true;
		ConnectionGuard.disconnect(mc, I18n.get("crashcushion.held"));
	}

	// The key repeats while it's held, which would open and close the pause menu all the time.
	public static boolean ignoreRepeat() {
		return Config.holdEscToLeave && (held > 0 || done);
	}

	public static void draw(GuiGraphicsExtractor graphics) {
		if (held < SHOW_NANOS) return;
		Minecraft mc = Minecraft.getInstance();
		long seconds = Math.max(1, (HOLD_NANOS - held + 999_999_999L) / 1_000_000_000L);
		graphics.nextStratum(); // above the screen
		String text = I18n.get("crashcushion.holding", seconds);
		int width = mc.font.width(text);
		int x = (graphics.guiWidth() - width) / 2;
		int y = graphics.guiHeight() - 50; // toasts and titles are at the top
		graphics.fill(x - 4, y - 4, x + width + 4, y + 12, 0xD0000000);
		graphics.text(mc.font, text, x, y, COLOR, true);
	}
}
