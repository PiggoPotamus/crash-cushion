package com.crashcushion.guard;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.crashcushion.CrashCushion;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

// Gets the game thread out of code that never finishes. Java can't stop another thread, so code that
// can take forever calls check(), which throws once the watchdog has asked for it.
//
// There are two reasons to ask. Recovering only drops something you can see, like a frame or a
// particle packet, and you keep playing. Leaving can stop anything, since the world is closed anyway.
public final class FreezeGuard {
	// Failing again this soon isn't a one-off, so it isn't recovered again.
	static final long ONCE_PER_NANOS = 30_000_000_000L;

	private enum Section { NONE, GAME, VISUAL }

	private record Request(long frame, boolean leaving) {}

	// not an Exception, so code that handles those lets it through
	private static final class StuckError extends Error {
		StuckError() {
			super("Crash Cushion stopped something that was stuck");
		}
	}

	private static volatile long frame;
	private static volatile Section section = Section.NONE;
	private static volatile @Nullable Request request;
	private static final Attempts ATTEMPTS = new Attempts();

	// only used on the client thread
	private static boolean stopping;
	private static long leftFrame = -1;

	private FreezeGuard() {}

	static final class Attempts {
		private boolean any;
		private long last;

		synchronized boolean claim(long now) {
			if (any && now - last < ONCE_PER_NANOS) return false;
			any = true;
			last = now;
			return true;
		}

		synchronized void clear() {
			any = false;
		}
	}

	// --- from code that can get stuck

	public static void check() {
		if (request != null) stop();
	}

	private static void stop() {
		Request asked = request;
		if (asked == null || !CrashCushion.onClientThread() || asked.frame != frame) return;
		if (section == Section.NONE || section == Section.GAME && !asked.leaving) return;
		stopping = true;
		throw new StuckError();
	}

	// --- from the watchdog. The frame is the one it saw being stuck, so a new one is never stopped

	static long frame() {
		return frame;
	}

	static boolean recover(long stuckFrame) {
		if (section != Section.VISUAL || !ATTEMPTS.claim(System.nanoTime())) return false;
		request = new Request(stuckFrame, false);
		return true;
	}

	static void leave(long stuckFrame) {
		request = new Request(stuckFrame, true);
	}

	// --- from the game loop

	static void newFrame() {
		frame++;
		request = null;
	}

	// Leaving stopped something this frame. Don't run into it again before the world is closed.
	public static boolean left() {
		return leftFrame == frame;
	}

	// packets, tasks and ticks
	public static void game(Runnable work) {
		run(Section.GAME, work);
	}

	// Anything that can be skipped without breaking the world. False if it was stopped or crashed.
	public static boolean visual(Runnable work) {
		return run(Section.VISUAL, work);
	}

	private static boolean run(Section type, Runnable work) {
		Section outer = section;
		section = type;
		try {
			work.run();
			if (!stopping) return true;
			stopped(null); // the game caught it, like it does for particles
			return false;
		} catch (Throwable e) {
			if (stopping) stopped(e);
			else if (type == Section.VISUAL && mayRecover(e)) recovered("The game crashed", e);
			else throw e;
			return false;
		} finally {
			section = outer;
		}
	}

	private static void stopped(@Nullable Throwable e) {
		stopping = false;
		boolean leaving = request != null && request.leaving;
		request = null;
		if (leaving) {
			leftFrame = frame;
			CrashCushion.LOGGER.warn("Stopped what the game was stuck on");
		} else {
			recovered("Stopped something that was stuck", e);
			ConnectionGuard.recovered();
		}
	}

	private static boolean mayRecover(Throwable e) {
		return Config.recoverRendering && (e instanceof Exception || e instanceof StackOverflowError)
			&& Minecraft.getInstance().level != null && ATTEMPTS.claim(System.nanoTime());
	}

	private static void recovered(String what, @Nullable Throwable e) {
		CrashCushion.LOGGER.error("{}, skipping it and carrying on", what, e);
		Alert.RECOVERED.hit();
	}

	// for the tests
	public static void forgetAttempts() {
		ATTEMPTS.clear();
	}
}
