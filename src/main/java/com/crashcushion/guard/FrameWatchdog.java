package com.crashcushion.guard;

import org.jspecify.annotations.Nullable;

// Keep the connection and its heartbeat together. Never hold the lock during network I/O.
final class FrameWatchdog<T> {
	private @Nullable T target;
	private static final long LONGEST_WAIT = 30_000_000_000L;
	private long lastFrame;
	private long realFrame; // waiting doesn't change this one

	synchronized void frame(@Nullable T connection, long now) {
		target = connection;
		touch(now);
	}

	synchronized @Nullable T expired(long now, int seconds) {
		if (target == null || seconds <= 0 || now - lastFrame < seconds * 1_000_000_000L) return null;
		T stalled = target;
		target = null;
		return stalled;
	}

	synchronized boolean waiting(long now, long nanos) {
		return target != null && now - lastFrame > nanos;
	}

	// still going, without a new frame
	synchronized void touch(long now) {
		lastFrame = realFrame = now;
	}

	// It gets more time while it waits, but it ends 30 seconds after the last frame, however often it waits and works
	// in between. False when that time is over. A longer limit stays as it is.
	synchronized boolean waits(long now, int seconds) {
		long since = now - realFrame;
		long moved = realFrame + Math.min(since, LONGEST_WAIT - seconds * 1_000_000_000L);
		if (moved - lastFrame > 0) lastFrame = moved;
		return since < LONGEST_WAIT;
	}

	synchronized int secondsWithoutFrame(long now) {
		return (int) ((now - realFrame) / 1_000_000_000L);
	}
}
