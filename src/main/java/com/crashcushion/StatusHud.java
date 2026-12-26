package com.crashcushion;

import com.crashcushion.guard.ConnectionGuard;
import com.crashcushion.guard.EntityGuard;
import com.crashcushion.guard.HoldToLeave;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;

// The small orange messages that say what's being held back or blocked right now.
public final class StatusHud implements HudElement {
	private static final int LINE_HEIGHT = 10;
	private static final int MARGIN = 2;
	private static final int HOTBAR_HEIGHT = 62; // hotbar, health and the action bar
	private static final int COLOR = 0xFFFFAA00;
	private final List<String> lines = new ArrayList<>();

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() == null) HoldToLeave.draw(graphics); // screens draw it themselves
		if (!Config.hudStatus || mc.level == null) return;
		collectMessages();
		if (lines.isEmpty()) return;

		Font font = mc.font;
		Config.HudPosition position = Config.hudPosition;
		int y = top(position, graphics.guiHeight(), lines.size() * LINE_HEIGHT);
		for (String line : lines) {
			graphics.text(font, line, left(position, graphics.guiWidth(), font.width(line)), y, COLOR, true);
			y += LINE_HEIGHT;
		}
	}

	private void collectMessages() {
		lines.clear();
		int queued = EntityGuard.queued();
		if (queued > 0) lines.add(I18n.get("crashcushion.queue", queued));
		Alert.appendRecentMessages(lines);
		int leavingIn = ConnectionGuard.loopSecondsLeft();
		if (leavingIn >= 0) lines.add(I18n.get("crashcushion.leaving", leavingIn));
	}

	private static int top(Config.HudPosition position, int screenHeight, int textHeight) {
		return switch (position) {
			case TOP_LEFT, TOP, TOP_RIGHT -> MARGIN;
			case LEFT, RIGHT -> (screenHeight - textHeight) / 2;
			case BOTTOM -> screenHeight - textHeight - HOTBAR_HEIGHT;
			case BOTTOM_LEFT, BOTTOM_RIGHT -> screenHeight - textHeight - MARGIN;
		};
	}

	private static int left(Config.HudPosition position, int screenWidth, int textWidth) {
		return switch (position) {
			case TOP_LEFT, LEFT, BOTTOM_LEFT -> MARGIN;
			case TOP, BOTTOM -> (screenWidth - textWidth) / 2;
			case TOP_RIGHT, RIGHT, BOTTOM_RIGHT -> screenWidth - textWidth - MARGIN;
		};
	}
}
