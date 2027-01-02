package com.crashcushion.guard.network;

import com.crashcushion.config.Config;
import com.crashcushion.guard.resource.PackLoad;
import com.crashcushion.guard.screen.DialogGuard;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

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
		boolean connected = mc.level != null || ConnectionGuard.connected() || PackLoad.loadingOnline();
		if (done || !connected && held == 0) return;
		held += held == 0 ? 1 : passed;
		if (held < HOLD_NANOS || !connected) return;
		held = 0;
		done = true;
		ConnectionGuard.kick(mc, I18n.get("crashcushion.held"));
	}

	// The key repeats while it's held, which would open and close the pause menu all the time.
	public static boolean ignoreRepeat() {
		return Config.holdEscToLeave && (held > 0 || done);
	}

	public static void draw(GuiGraphicsExtractor graphics) {
		if (held < SHOW_NANOS) {
			String blocked = DialogGuard.whyNotJoining();
			if (blocked != null) draw(graphics, blocked, 30); // above the Cancel button
			return;
		}
		long seconds = Math.max(1, Math.ceilDiv(HOLD_NANOS - held, 1_000_000_000L));
		draw(graphics, I18n.get("crashcushion.holding", seconds), graphics.guiHeight() - 50); // toasts and titles are at the top
	}

	// Resource packs cover the whole screen while they load, and some never finish.
	public static void drawWhileLoading(GuiGraphicsExtractor graphics) {
		if (held >= SHOW_NANOS) {
			draw(graphics);
		} else if (Config.holdEscToLeave && PackLoad.slow() && (ConnectionGuard.connected() || PackLoad.loadingOnline())) {
			draw(graphics, I18n.get("crashcushion.slowpack"), graphics.guiHeight() - 50);
		}
	}

	private static void draw(GuiGraphicsExtractor graphics, String text, int y) {
		Minecraft mc = Minecraft.getInstance();
		graphics.nextStratum(); // above the screen
		for (var line : mc.font.split(Component.literal(text), graphics.guiWidth() - 20)) {
			int width = mc.font.width(line);
			int x = (graphics.guiWidth() - width) / 2;
			graphics.fill(x - 4, y - 4, x + width + 4, y + 12, 0xD0000000);
			graphics.text(mc.font, line, x, y, COLOR, true);
			y += 16;
		}
	}
}
