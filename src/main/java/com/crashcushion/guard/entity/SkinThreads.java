package com.crashcushion.guard.entity;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import net.minecraft.TracingExecutor;

// Vanilla starts a new thread for every head it looks up, and thousands of made-up players stop the game.
// Skins have their own, so looking up heads doesn't hold up the ones of real players.
public final class SkinThreads {
	private static final int THREADS = 16;
	private static final int MAX_WAITING = 2000;
	private static final ThreadPoolExecutor LOOKUPS = pool("Player lookup");
	private static final ThreadPoolExecutor DOWNLOADS = pool("Skin download");

	private SkinThreads() {}

	private static ThreadPoolExecutor pool(String name) {
		var pool = new ThreadPoolExecutor(THREADS, THREADS, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), task -> {
			Thread thread = new Thread(task, name);
			thread.setDaemon(true);
			return thread;
		});
		pool.allowCoreThreadTimeOut(true);
		return pool;
	}

	public static TracingExecutor lookups() {
		return new TracingExecutor(LOOKUPS);
	}

	public static TracingExecutor downloads() {
		return new TracingExecutor(DOWNLOADS);
	}

	public static boolean tooManyLookups() {
		return LOOKUPS.getQueue().size() >= MAX_WAITING;
	}
}
