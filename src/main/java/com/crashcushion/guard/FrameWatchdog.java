package com.crashcushion.guard;

import org.jspecify.annotations.Nullable;

// Keep the connection and its heartbeat together. Never hold the lock during network I/O.
final class FrameWatchdog<T> {
	private @Nullable T target;
	private long lastFrame;

	synchronized void frame(@Nullable T connection, long now) {
		target = connection;
		lastFrame = now;
	}

	synchronized @Nullable T expired(long now, int seconds) {
		if (target == null || seconds <= 0 || now - lastFrame < seconds * 1_000_000_000L) return null;
		T stalled = target;
		target = null;
		return stalled;
	}

	// still going, without a new frame
	synchronized void touch(long now) {
		lastFrame = now;
	}
}
