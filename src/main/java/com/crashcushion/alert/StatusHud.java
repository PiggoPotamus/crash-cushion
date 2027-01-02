package com.crashcushion.alert;

import com.crashcushion.config.Config;
import com.crashcushion.guard.entity.EntityQueue;
import com.crashcushion.guard.network.HoldToLeave;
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
		int screenWidth = graphics.guiWidth();
		int screenHeight = graphics.guiHeight();
		int textHeight = lines.size() * LINE_HEIGHT;
		int freeHeight = screenHeight - MARGIN - (position == Config.HudPosition.BOTTOM ? HOTBAR_HEIGHT : MARGIN);
		float size = Math.min(Config.hudSize / 100f, (float) freeHeight / textHeight);
		for (String line : lines) size = Math.min(size, (screenWidth - 2f * MARGIN) / font.width(line));
		if (size <= 0) return;

		float y = top(position, screenHeight, Math.round(textHeight * size));
		var pose = graphics.pose();
		for (String line : lines) {
			pose.pushMatrix();
			pose.translate(left(position, screenWidth, Math.round(font.width(line) * size)), y);
			pose.scale(size, size);
			graphics.text(font, line, 0, 0, COLOR, true);
			pose.popMatrix();
			y += LINE_HEIGHT * size;
		}
	}

	private void collectMessages() {
		lines.clear();
		int queued = EntityQueue.queued();
		if (queued > 0) lines.add(Alert.verbose(I18n.get("crashcushion.queue", queued), EntityQueue.waitingFor()));
		Alert.appendRecentMessages(lines);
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
