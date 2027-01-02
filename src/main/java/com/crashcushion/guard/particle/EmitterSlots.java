package com.crashcushion.guard.particle;

import java.util.Arrays;

// How many of one particle may run at the same time. Every particle of a type lives equally long, so
// a slot is free again after that many ticks and the oldest slot is always the next one to free up.
final class EmitterSlots {
	private final long[] busyUntil;
	private final int lifetime;
	private int oldest;

	EmitterSlots(int slots, int lifetime) {
		busyUntil = new long[slots];
		this.lifetime = lifetime;
	}

	boolean claim(long tick) {
		if (busyUntil[oldest] > tick) return false;
		busyUntil[oldest] = tick + lifetime;
		oldest = (oldest + 1) % busyUntil.length;
		return true;
	}

	void clear() {
		Arrays.fill(busyUntil, 0);
	}
}
