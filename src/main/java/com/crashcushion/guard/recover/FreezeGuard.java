package com.crashcushion.guard.recover;

import com.crashcushion.CrashCushion;
import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.item.NestingGuard;
import com.crashcushion.guard.network.ConnectionGuard;
import com.google.common.util.concurrent.ExecutionError;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundStartConfigurationPacket;
import net.minecraft.util.thread.BlockableEventLoop;
import org.jspecify.annotations.Nullable;

// Keeps the game going when part of it crashes or never finishes. Everything runs in parts: a packet, the
// tick of one entity, drawing one frame. If a part fails, only that part and what caused it are dropped.
//
// Java can't stop another thread, so code that can take forever calls check(), which throws once the
// watchdog has asked for it. When recovering, it drops the part and you keep playing. When leaving,
// it stops everything, since the world is closed anyway.
public final class FreezeGuard {
	// If it fails again this soon, a freeze disconnects and a crash goes back to the menu.
	static final long ONCE_PER_NANOS = 30_000_000_000L;
	private static final long LOG_NANOS = 5_000_000_000L;
	private static final int LEAVE_FRAMES = 20;
	private static final long WHOLE_FRAME = -1;
	private static final int MAX_KINDS = 50;

	private enum Section { NONE, GAME, VISUAL }

	private record Request(long frame, long part, boolean leaving) {}

	// Gets rid of what a part failed on. False if it's still there and will fail again.
	public interface Cause {
		boolean drop();
	}

	// not an Exception, so code that handles those lets it through
	private static final class StuckError extends Error {
		StuckError() {
			super("Crash Cushion stopped something that was stuck");
		}
	}

	private static volatile long frame;
	// Only the client thread writes these two, for every entity and block. setRelease doesn't wait until the watchdog
	// can see them, like volatile does. If that one asks too late because of it, stop() sees the newest and ignores it.
	private static final AtomicLong PART = new AtomicLong(); // a new number whenever one starts or ends
	private static final AtomicReference<Section> SECTION = new AtomicReference<>(Section.NONE);
	private static volatile @Nullable Request request;
	private static final Attempts ATTEMPTS = new Attempts();

	// only used on the client thread
	private static boolean stopping;
	private static boolean causeGone;
	private static long leftFrame = -1;
	private static long menuFrame = -1;
	private static boolean logged;
	private static long lastLog;
	private static final Set<String> KINDS = new HashSet<>();

	// only used by the watchdog
	private static long seenPart = -1;
	private static int seenTimes;

	private FreezeGuard() {}

	static final class Attempts {
		private boolean any;
		private long last;

		synchronized boolean free(long now) {
			return !any || now - last >= ONCE_PER_NANOS;
		}

		synchronized boolean claim(long now) {
			if (!free(now)) return false;
			any = true;
			last = now;
			return true;
		}

		synchronized void clear() {
			any = false;
		}
	}

	public static void check() {
		if (request != null) stop();
	}

	private static void stop() {
		Request asked = request;
		if (asked == null || !CrashCushion.onClientThread() || asked.frame != frame || SECTION.getPlain() == Section.NONE) return;
		if (!asked.leaving && (asked.part == WHOLE_FRAME ? SECTION.getPlain() != Section.VISUAL : asked.part != PART.getPlain())) return;
		// Only now, since what was slow can also finish by itself.
		if (!asked.leaving && !stopping && !ATTEMPTS.claim(System.nanoTime())) return;
		stopping = true;
		throw new StuckError();
	}

	// The watchdog calls these. The frame is the one it saw being stuck, so a new one is never stopped.

	public static long frame() {
		return frame;
	}

	public static boolean recover(long stuckFrame) {
		return SECTION.get() == Section.VISUAL && ask(new Request(stuckFrame, WHOLE_FRAME, false));
	}

	// only once for the same thing, and never instead of leaving
	private static boolean ask(Request next) {
		Request asked = request;
		if (asked != null && asked.frame == next.frame && (asked.leaving || asked.equals(next))) return false;
		if (!ATTEMPTS.free(System.nanoTime())) return false;
		request = next;
		return true;
	}

	// Dropping a packet or an entity is worse than skipping a frame, so it has to be the same one all the time.
	// Counting how often it was seen leaves out the time the whole computer was busy or asleep.
	public static boolean stuckInGame(int times) {
		long now = PART.get();
		if (SECTION.get() != Section.GAME || now != seenPart) {
			seenPart = now;
			seenTimes = 0;
			return false;
		}
		if (++seenTimes < times) return false;
		seenTimes = 0;
		return true;
	}

	// what it's doing is meant to take long
	public static void notStuck() {
		seenPart = -1;
		seenTimes = 0;
	}

	public static boolean recoverGame() {
		return ask(new Request(frame, seenPart, false));
	}

	public static void leave(long stuckFrame) {
		request = new Request(stuckFrame, WHOLE_FRAME, true);
	}

	public static void newFrame(Minecraft mc) {
		frame++;
		request = null;
		causeGone = false;
		if (mc.level == null) menuFrame = -1;
	}

	// Leaving stopped something this frame. Don't run into it again before the world is closed.
	public static boolean left() {
		return leftFrame == frame;
	}

	// packets, tasks and ticks
	public static boolean game(Runnable work) {
		return run(Section.GAME, null, work);
	}

	public static boolean game(Cause cause, Runnable work) {
		return run(Section.GAME, cause, work);
	}

	// Anything that can be skipped without breaking the world. False if it was stopped or crashed.
	public static boolean visual(Runnable work) {
		return run(Section.VISUAL, null, work);
	}

	public static boolean visual(Cause cause, Runnable work) {
		return run(Section.VISUAL, cause, work);
	}

	// The game can't go on without some of them, so those still disconnect.
	public static void packet(@Nullable Packet<?> packet, Runnable handle) {
		if (!CrashCushion.onClientThread() || packet instanceof ClientboundLoginPacket || packet instanceof ClientboundRespawnPacket
			|| packet instanceof ClientboundStartConfigurationPacket || packet instanceof ClientboundDisconnectPacket) {
			handle.run();
		} else {
			game(() -> true, handle);
		}
	}

	// For packets this mod held back. The game isn't handling packets anymore by then, so an error would close
	// it instead of only disconnecting. The packet is only for the report.
	public static void late(ClientCommonPacketListenerImpl listener, @Nullable Packet<?> packet, Runnable handle) {
		if (packet != null && !listener.shouldHandleMessage(packet)) return;
		try {
			packet(packet, handle);
		} catch (Exception e) {
			if (outOfMemory(e)) throw e;
			listener.onPacketError(packet, e);
		} catch (StackOverflowError | ExecutionError e) {
			if (!Config.vanillaCrashFixes || !NestingGuard.outOfStack(e)) throw e;
			listener.onPacketError(packet, new NestingGuard.TooDeep(e));
		}
	}

	// A key or a click. The game already ignores most errors in those and keeps the screen open, so only
	// the ones that would close it are handled here.
	public static void input(Runnable work) {
		RuntimeException[] ignored = {null};
		game(Broken::screen, () -> {
			try {
				work.run();
			} catch (RuntimeException e) {
				if (stopping || BlockableEventLoop.isNonRecoverable(e)) throw e;
				ignored[0] = e;
			}
		});
		if (ignored[0] != null) throw ignored[0];
	}

	// For small things that can be left out without losing the part around them, like how one item looks.
	// True if it can go on without it. Also used by the threads that build chunks.
	public static boolean skip(Throwable e) {
		if (CrashCushion.onClientThread() && stopping || !Config.recoverRendering || !survivable(e)) return false;
		recovered("Part of the picture crashed", e);
		return true;
	}

	// For something that was found to be the cause, but where the part around it has to be dropped too.
	public static void blame(Cause cause) {
		causeGone |= drop(cause);
	}

	private static boolean run(Section type, @Nullable Cause cause, Runnable work) {
		Section outer = SECTION.getPlain();
		SECTION.setRelease(type);
		nextPart();
		try {
			work.run();
			if (!stopping) return true;
			if (outer != Section.NONE && leaving()) throw new StuckError();
			stopped(null, cause); // the game caught it, like it does for particles
			return false;
		} catch (Throwable e) {
			if (stopping) {
				if (outer != Section.NONE && leaving()) throw e;
				stopped(e, cause);
			} else if (!crashed(e, cause)) {
				throw e;
			}
			return false;
		} finally {
			SECTION.setRelease(outer);
			nextPart();
		}
	}

	private static void nextPart() {
		PART.setRelease(PART.getPlain() + 1);
	}

	private static boolean leaving() {
		Request asked = request;
		return asked != null && asked.leaving;
	}

	private static void stopped(@Nullable Throwable e, @Nullable Cause cause) {
		stopping = false;
		boolean leaving = leaving();
		request = null;
		if (leaving) {
			leftFrame = frame;
			CrashCushion.LOGGER.warn("Stopped what the game was stuck on");
		} else {
			drop(cause);
			causeGone = false;
			recovered("Stopped something that was stuck", e);
			ConnectionGuard.recovered();
		}
	}

	private static boolean crashed(Throwable e, @Nullable Cause cause) {
		Minecraft mc = Minecraft.getInstance();
		if (!Config.recoverRendering || !survivable(e)) return false;
		// a frame is drawn after the world is closed too, on the way to the menu
		if (mc.level == null && !goingToMenu()) return false;
		boolean gone = drop(cause) || causeGone;
		causeGone = false;
		if (!gone && !ATTEMPTS.claim(System.nanoTime()) && !backToMenu(mc, e)) return false;
		recovered("The game crashed", e);
		return true;
	}

	private static boolean outOfMemory(Throwable e) {
		int depth = 0;
		for (Throwable cause = e; cause != null && depth++ < 50; cause = cause.getCause()) {
			if (cause instanceof OutOfMemoryError) return true;
		}
		return false;
	}

	static boolean survivable(Throwable e) {
		return !outOfMemory(e) && (e instanceof Exception || NestingGuard.outOfStack(e) || e instanceof LinkageError);
	}

	// It keeps crashing on something that can't be dropped. Better to lose the world than the whole game.
	private static boolean backToMenu(Minecraft mc, Throwable e) {
		if (menuFrame >= 0) return goingToMenu();
		menuFrame = frame;
		var listener = mc.getConnection();
		var level = mc.level;
		var player = mc.player;
		String failure = e.getClass().getSimpleName();
		mc.schedule(() -> {
			// packets come first and can bring another dimension
			if (listener != null && level != null && mc.getConnection() == listener && mc.level == level && mc.player == player) {
				ConnectionGuard.kick(mc, I18n.get("crashcushion.crashed") + ": " + failure);
			} else menuFrame = -1;
		});
		return true;
	}

	private static boolean goingToMenu() {
		return menuFrame >= 0 && frame - menuFrame < LEAVE_FRAMES;
	}

	// Going back to the menu. Stopped halfway, the screen isn't ready yet and the game closes.
	public static void finish(Runnable work) {
		Section before = SECTION.getPlain();
		SECTION.setRelease(Section.NONE);
		try {
			work.run();
		} finally {
			SECTION.setRelease(before);
		}
	}

	private static boolean drop(@Nullable Cause cause) {
		if (cause == null) return false;
		Section before = SECTION.getPlain();
		SECTION.setRelease(Section.NONE); // the watchdog can't stop this, nothing would catch it
		try {
			return cause.drop();
		} catch (Throwable e) {
			if (!survivable(e)) throw e;
			CrashCushion.LOGGER.warn("Couldn't drop the cause", e);
			return false;
		} finally {
			SECTION.setRelease(before);
		}
	}

	private static synchronized void recovered(String what, @Nullable Throwable e) {
		Alert.RECOVERED.hit(Why.RECOVERED);
		String dropped = CrashCushion.onClientThread() ? Broken.takeName() : null;
		// a server can send broken things all the time, but the first of each kind should be in the log
		long now = System.nanoTime();
		String kind = e == null ? what : e.getClass().getName() + (e.getStackTrace().length == 0 ? "" : e.getStackTrace()[0]);
		boolean first = KINDS.size() < MAX_KINDS && KINDS.add(kind);
		if (!first && logged && now - lastLog < LOG_NANOS) return;
		logged = true;
		lastLog = now;
		CrashCushion.LOGGER.error("{}, skipping it and carrying on{}", what, dropped == null ? "" : ". Left out: " + dropped, e);
	}

	public static void onLogin() {
		menuFrame = -1;
	}

	// for a new server
	public static void forgetAttempts() {
		ATTEMPTS.clear();
	}
}
