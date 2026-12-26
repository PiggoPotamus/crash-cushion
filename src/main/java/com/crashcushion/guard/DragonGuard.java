package com.crashcushion.guard;

public final class DragonGuard {
	public static final int DEATH_TICKS = 200;

	private DragonGuard() {}

	public static int beforeTick(int ticks) {
		// Vanilla increments the timer before checking for removal.
		return ticks < 0 || ticks > DEATH_TICKS ? DEATH_TICKS - 1 : ticks;
	}

	public static int renderTime(int ticks) {
		return Math.clamp(ticks, 0, DEATH_TICKS);
	}
}
