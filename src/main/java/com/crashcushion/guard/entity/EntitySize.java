package com.crashcushion.guard.entity;

import com.crashcushion.config.Config;

// Sizes of entities that the game can't handle.
public final class EntitySize {
	private static final float MAX_FLAME_RATIO = 64; // an enderman, the thinnest mob, is about 5 times as tall as wide
	private static final int MAX_MOUNT_COLUMNS = 1024;

	// vanilla stops at 16 and 127, and some mods have bigger paintings
	private static final int MAX_PAINTING = 64;
	private static final int MAX_SLIME = 127;

	private EntitySize() {}

	// false for normal sizes. NaN counts as too thin, and so does no width
	public static boolean tooThinForFire(float width, float height) {
		return Config.vanillaCrashFixes && !(height <= width * MAX_FLAME_RATIO);
	}

	public static float limitSize(float size) {
		if (!Config.vanillaCrashFixes) return size;
		return Float.isFinite(size) ? (float) Math.clamp(size, -MoveGuard.MAX_COORDINATE, MoveGuard.MAX_COORDINATE) : 0;
	}

	public static int limitPainting(int blocks) {
		return Config.vanillaCrashFixes ? Math.clamp(blocks, 1, MAX_PAINTING) : blocks;
	}

	public static int limitSlime(int size) {
		return Config.vanillaCrashFixes ? Math.clamp(size, 1, MAX_SLIME) : size;
	}

	public static boolean badMountColumns(int columns) {
		return Config.vanillaCrashFixes && (columns < 0 || columns > MAX_MOUNT_COLUMNS);
	}
}
