package com.crashcushion.guard;

import net.minecraft.client.resources.language.I18n;
import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.crashcushion.CrashCushion;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

// Death and dimension loops, low FPS disconnect and the freeze watchdog.
public final class ConnectionGuard {
	// Dying or changing dimension over and over closes every screen, so you can't quit. It has to go on
	// for the whole countdown.
	private static final long SPAM_WINDOW_MS = 3000;
	private static final int SPAM_RESPAWNS = 3;
	private static final ArrayDeque<Long> RESPAWNS = new ArrayDeque<>();
	private static long loopSince = -1;
	private static final long REPORT_MS = 30_000;
	private static final int STACK_LINES = 30;

	private static long lastFrameNanos = -1;
	private static final FrameTimes FRAMES = new FrameTimes();
	private static volatile int entityCount;
	private static volatile Thread renderThread;
	private static volatile boolean reported;
	private static int slowFrames;
	private static boolean disconnecting;
	private static volatile boolean loading; // single frames can take long while joining

	private static final FrameWatchdog<Connection> WATCHDOG = new FrameWatchdog<>();
	private static final FrameWatchdog<Boolean> RECOVERY = new FrameWatchdog<>();

	public static void pauseMonitoring() {
		WATCHDOG.frame(null, 0);
		RECOVERY.frame(null, 0);
		lastFrameNanos = -1;
		FRAMES.pause();
		slowFrames = 0;
	}

	private ConnectionGuard() {}

	public static void reset() {
		pauseMonitoring();
		RESPAWNS.clear();
		loopSince = -1;
		entityCount = 0;
		FRAMES.clear();
		reported = false;
	}

	private static boolean joining;

	public static void onLogin(Connection connection) {
		joining = true;
		// it can freeze before the first frame in the world already
		Minecraft mc = Minecraft.getInstance();
		if (mc.isWindowActive() && !mc.isLocalServer()) watchLoading(connection, System.nanoTime());
	}

	private static void watchLoading(@Nullable Connection connection, long now) {
		renderThread = Thread.currentThread();
		loading = true;
		WATCHDOG.frame(connection, now);
	}

	// from logging in until the first respawn or change of dimension
	public static boolean joining() {
		return joining;
	}

	public static void onRespawn(boolean counts) {
		joining = false;
		if (!counts) return;
		Minecraft mc = Minecraft.getInstance();
		if (!Config.dimensionLoopGuard || mc.isLocalServer()) return;
		// Only the three most recent changes can affect the threshold.
		if (RESPAWNS.size() == SPAM_RESPAWNS) RESPAWNS.removeFirst();
		RESPAWNS.addLast(System.currentTimeMillis());
		checkLoop(mc);
	}

	// seconds until we leave, or -1 if there's no loop going on
	public static int loopSecondsLeft() {
		if (loopSince < 0) return -1;
		return (int) Math.max(0, Config.dimensionLoopSeconds - (System.currentTimeMillis() - loopSince) / 1000);
	}

	private static void checkLoop(Minecraft mc) {
		long now = System.currentTimeMillis();
		while (!RESPAWNS.isEmpty() && now - RESPAWNS.peekFirst() > SPAM_WINDOW_MS) {
			RESPAWNS.pollFirst();
		}
		if (!Config.dimensionLoopGuard) RESPAWNS.clear();
		if (RESPAWNS.size() < SPAM_RESPAWNS) {
			loopSince = -1;
			return;
		}
		if (loopSince < 0) loopSince = now;
		if (now - loopSince >= Config.dimensionLoopSeconds * 1000L) {
			loopSince = -1;
			RESPAWNS.clear();
			disconnect(mc, I18n.get("crashcushion.loop", Config.dimensionLoopSeconds));
		}
	}

	// --- frame times

	// called at the start of every frame on the render thread
	public static void onFrame(Minecraft mc) {
		FreezeGuard.newFrame();
		HoldToLeave.newFrame(mc);
		if (loopSince >= 0) checkLoop(mc);
		ClientPacketListener listener = mc.getConnection();
		if (mc.level == null || listener == null || !mc.isWindowActive()
			|| mc.gui.overlay() instanceof LoadingOverlay) {
			pauseMonitoring();
			return;
		}

		long now = System.nanoTime();
		boolean remote = !mc.isLocalServer();
		if (mc.gui.screen() instanceof LevelLoadingScreen || mc.gui.screen() instanceof ProgressScreen) {
			pauseMonitoring();
			watchLoading(remote ? listener.getConnection() : null, now);
			return;
		}
		// the new frame first, or a slow one while loading could count with the shorter limit
		WATCHDOG.frame(remote ? listener.getConnection() : null, now);
		loading = false;
		renderThread = Thread.currentThread();
		RECOVERY.frame(true, now);
		double frameMs = lastFrameNanos < 0 ? 0 : (now - lastFrameNanos) / 1e6;
		lastFrameNanos = now;
		FRAMES.add(frameMs, mc.getFramerateLimitTracker().getFramerateLimit());
		entityCount = mc.level.getEntityCount();

		if (!Config.lowFpsDisconnect || !remote || !FRAMES.isSlow(frameMs, Config.lowFpsFrameMs)) {
			slowFrames = 0;
		} else if (++slowFrames >= Config.lowFpsFrames) {
			slowFrames = 0;
			disconnect(mc, I18n.get("crashcushion.fps", Math.max(1, 1000 / Config.lowFpsFrameMs), Config.lowFpsFrames));
		}
	}

	// slow frames while lots of entities are loaded: let the queue hold new ones
	public static boolean holdEntities() {
		return entityCount > Config.entityPauseMinEntities && FRAMES.averageBelow(Config.entityPauseBelowFps);
	}

	// --- saying why. Only numbers from this mod: no chat, packet contents, items or addresses

	private static void report(String why) {
		reported = true;
		CrashCushion.LOGGER.warn("{}. Entities loaded: {}, waiting to spawn: {}. Block updates waiting: {}. Last frames in ms: {}. Limits hit in the last 30s: {}",
			why, entityCount, EntityGuard.queued(), BlockEntityGuard.pendingUpdates(), FRAMES.summary(), Alert.recent(REPORT_MS));
	}

	// the only trace of what the game was stuck on
	private static StackTraceElement[] stuckStack() {
		Thread stuck = renderThread;
		return stuck == null ? new StackTraceElement[0] : stuck.getStackTrace();
	}

	private static void logStack(StackTraceElement[] stack) {
		if (stack.length == 0) return;
		StringBuilder text = new StringBuilder("The game was stuck here:");
		for (int i = 0; i < Math.min(stack.length, STACK_LINES); i++) text.append("\n\tat ").append(stack[i]);
		CrashCushion.LOGGER.warn(text.toString());
	}

	// The server can kick you for falling behind too, so say what was going on then as well.
	public static void onDisconnected(boolean local) {
		if (!local && !reported && !Alert.recent(REPORT_MS).equals("none")) report("Connection ended while limits were being hit");
	}

	// --- leaving

	public static void disconnect(Minecraft mc, String reason) {
		if (disconnecting) return;
		disconnecting = true;
		try {
			report("Disconnecting: " + reason);
			Component message = Component.literal(reason);
			if (mc.level != null) {
				mc.disconnectFromWorld(message);
				return;
			}
			ClientPacketListener listener = mc.getConnection();
			if (listener != null) listener.getConnection().disconnect(message);
			mc.disconnectWithProgressScreen();
			mc.gui.setScreen(new JoinMultiplayerScreen(new TitleScreen()));
		} finally {
			disconnecting = false;
		}
	}

	// If the game thread is stuck, close the socket from here so the server stops sending whatever is
	// freezing us, and have FreezeGuard get the thread out so the menu can come back.
	public static void startWatchdog() {
		Thread.ofPlatform().daemon().name("Crash Cushion watchdog").start(() -> {
			while (true) {
				try {
					Thread.sleep(100);
					checkFrozen();
				} catch (InterruptedException e) {
					return;
				} catch (Throwable e) { // running out of memory too, it has to keep watching
					CrashCushion.LOGGER.warn("Freeze disconnect failed", e);
				}
			}
		});
	}

	private static void checkFrozen() {
		long frame = FreezeGuard.frame();
		long now = System.nanoTime();
		if (Config.recoverRendering && RECOVERY.expired(now, Config.recoverSeconds) != null) {
			StackTraceElement[] stack = stuckStack(); // before it's stopped
			if (FreezeGuard.recover(frame)) {
				CrashCushion.LOGGER.warn("No frame for {}s, trying to recover", Config.recoverSeconds);
				logStack(stack);
			}
		}
		if (!Config.freezeDisconnect) return;
		int limit = loading ? Config.joiningFreezeSeconds : Config.freezeWatchdogSeconds;
		Connection connection = WATCHDOG.expired(now, limit);
		if (connection == null || !connection.isConnected()) return;
		StackTraceElement[] stack = stuckStack();
		// Closing the socket resets the numbers, so write them down first, but always close it.
		try {
			report("Closing server connection after " + limit + "s without a frame");
		} finally {
			connection.disconnect(Component.translatable("crashcushion.freeze", limit));
			// Run vanilla cleanup as soon as the client can process tasks again.
			Minecraft mc = Minecraft.getInstance();
			mc.execute(() -> {
				ClientPacketListener current = mc.getConnection();
				if (current != null && current.getConnection() == connection && !connection.isConnected()) {
					connection.handleDisconnection();
				}
			});
			FreezeGuard.leave(frame);
		}
		logStack(stack);
	}

	// It's running again, so the time it was stuck doesn't count towards disconnecting.
	static void recovered() {
		WATCHDOG.touch(System.nanoTime());
		lastFrameNanos = -1;
	}
}
