package com.crashcushion.guard.entity;

import com.crashcushion.config.Config;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

// Boxes in the world where entities are waiting to spawn or were dropped.
public final class QueueHighlight {
	private static final int MAX_BOXES = 2048;
	private static final int MAX_LABELS = 64;
	private static final long DROPPED_SHOW_MS = 15_000;

	private static final int QUEUED_COLOR = ARGB.color(255, 255, 210, 0);
	private static final int DROPPED_COLOR = ARGB.color(255, 255, 60, 60);

	private static final Map<BlockPos, Cell> CELLS = new HashMap<>();

	// what's waiting or was dropped in one block
	private static final class Cell {
		private int queued;
		private int dropped;
		private long droppedUntil;
	}

	private QueueHighlight() {}

	private static Cell cell(BlockPos pos) {
		return CELLS.computeIfAbsent(pos, at -> new Cell());
	}

	static void addQueued(BlockPos pos) {
		cell(pos).queued++;
	}

	static void removeQueued(BlockPos pos) {
		Cell cell = CELLS.get(pos);
		if (cell != null && cell.queued > 0) cell.queued--;
	}

	static void addDropped(BlockPos pos) {
		// there's room for all the waiting ones, and no more than MAX_BOXES are drawn
		if (!Config.entityHighlight || CELLS.size() >= (long) Config.entityMaxQueued + MAX_BOXES) return;
		Cell cell = cell(pos);
		long now = System.currentTimeMillis();
		if (cell.droppedUntil <= now) cell.dropped = 0;
		cell.dropped++;
		cell.droppedUntil = now + DROPPED_SHOW_MS;
	}

	static void clear() {
		CELLS.clear();
	}

	static void draw(ClientLevel level) {
		if (CELLS.isEmpty()) return;
		long now = System.currentTimeMillis();
		CELLS.values().removeIf(cell -> cell.queued <= 0 && cell.droppedUntil <= now);
		if (!Config.entityGuard || !Config.entityHighlight) return;
		// while the world is frozen the game keeps what's drawn, and it would pile up
		if (!level.tickRateManager().runsNormally()) return;
		int drawn = 0;
		for (Map.Entry<BlockPos, Cell> entry : CELLS.entrySet()) {
			if (drawn == MAX_BOXES) return;
			Cell cell = entry.getValue();
			drawBox(entry.getKey(), cell, cell.droppedUntil > now, drawn < MAX_LABELS);
			drawn++;
		}
	}

	private static void drawBox(BlockPos pos, Cell cell, boolean dropped, boolean label) {
		int color = dropped ? DROPPED_COLOR : QUEUED_COLOR;
		Gizmos.cuboid(new AABB(pos).inflate(0.05), GizmoStyle.strokeAndFill(color, 1.5F, ARGB.color(20, color)));
		if (!label) return;
		List<String> parts = new ArrayList<>();
		if (dropped) parts.add(I18n.get("crashcushion.dropped", cell.dropped));
		if (cell.queued > 0) parts.add(I18n.get("crashcushion.queued", cell.queued));
		Gizmos.billboardText(String.join(", ", parts), Vec3.atLowerCornerWithOffset(pos, 0.5, 1.3, 0.5),
			TextGizmo.Style.forColor(color).withScale(0.4F));
	}
}
