package com.crashcushion.guard.network;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.StringJoiner;

// Recent frame times. The game slows itself down on purpose when you're AFK (10 FPS after ten
// minutes) or picked a low FPS limit, and that must never look like lag.
final class FrameTimes {
	private static final int KEPT = 20;
	private final double[] recent = new double[KEPT];
	private long count; // an int runs out after a few weeks
	private double average;
	private double limitMs;

	void add(double ms, int fpsLimit) {
		limitMs = fpsLimit <= 0 ? 0 : 1000.0 / fpsLimit;
		average = average * 0.8 + ms * 0.2;
		recent[(int) (count++ % KEPT)] = ms;
	}

	// a pause is not a slow frame. The recent ones stay for the disconnect report
	void pause() {
		average = 0;
	}

	void clear() {
		pause();
		count = 0;
	}

	boolean averageBelow(int fps) {
		return fps > 0 && average > Math.max(1000.0 / fps, limitMs * 1.25);
	}

	boolean isSlow(double ms, int slowMs) {
		return ms >= Math.max(slowMs, limitMs * 1.5);
	}

	// 2, 1.6 or 0.01
	static String fps(int ms) {
		BigDecimal fps = BigDecimal.valueOf(1000.0 / ms);
		return fps.round(new MathContext(ms > 1000 ? 1 : 2, RoundingMode.HALF_UP)).stripTrailingZeros().toPlainString();
	}

	FrameTimes snapshot() {
		FrameTimes copy = new FrameTimes();
		System.arraycopy(recent, 0, copy.recent, 0, KEPT);
		copy.count = count;
		return copy;
	}

	String summary() {
		long first = Math.max(0, count - KEPT);
		StringJoiner text = new StringJoiner(" ");
		for (long i = first; i < count; i++) text.add(Long.toString(Math.round(recent[(int) (i % KEPT)])));
		return count == 0 ? "none" : text.toString();
	}
}
