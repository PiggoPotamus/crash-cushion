package com.crashcushion.guard.network;

import com.crashcushion.CrashCushion;
import com.crashcushion.alert.Alert;
import com.crashcushion.config.Config;
import com.crashcushion.guard.block.BlockEntityGuard;
import com.crashcushion.guard.entity.EntityQueue;
import com.crashcushion.guard.recover.FreezeGuard;
import com.crashcushion.guard.resource.PackLoad;
import com.crashcushion.guard.screen.DialogGuard;
import com.mojang.blaze3d.systems.RenderSystem;
import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

// Low FPS disconnect and the freeze watchdog.
public final class ConnectionGuard {
	private static final long REPORT_MS = 30_000;
	private static final int STACK_LINES = 30;
	private static final int POLL_MS = 100;
	private static final long SHADER_CHECK_NANOS = 1_000_000_000L;
	private static final long LATE_NANOS = 500_000_000L;
	private static final long PAUSED_NANOS = 3_500_000_000L; // has to be less than the 4 seconds that count as a freeze
	public static final int PAUSE_MIN_ENTITIES = 2000;
	private static final boolean IRIS = FabricLoader.getInstance().isModLoaded("iris");
	private static final Set<String> SHADER_WORK = Set.of("preparePipeline", "createPipeline", "loadShaderpack", "reload");

	private static final FrameTimes FRAMES = new FrameTimes();
	private static final FrameWatchdog<Connection> WATCHDOG = new FrameWatchdog<>();
	private static final FrameWatchdog<Boolean> RECOVERY = new FrameWatchdog<>();
	private static final Waits WAITS = new Waits();
	private static final Diagnostics EMPTY = new Diagnostics(0, 0, new Alert.Blocks(0, 0), new FrameTimes());

	private static long lastFrameNanos = -1;
	private static int slowFrames;
	private static int entityCount;
	private static boolean disconnecting;
	private static volatile boolean loading; // single frames can take long while joining
	private static volatile boolean watchGame; // on a server and not loading
	private static volatile WeakReference<Connection> current = new WeakReference<>(null);
	private static volatile long joinedAt;

	// for the report
	private static volatile Thread renderThread;
	private static volatile Diagnostics latest = EMPTY;
	private static volatile boolean reported;
	private static volatile @Nullable Component closedFor;

	// only used by the watchdog
	private static boolean compiling;
	private static long lastPoll;

	private record Diagnostics(int loaded, int queued, Alert.Blocks blocks, FrameTimes frames) {}

	// Checks if the game is waiting instead of busy, like when a mod waits for the internet after a click. A server makes
	// the game work too much, it doesn't make it wait. Takes several looks in a row, since a busy game also waits for its
	// other threads now and then.
	static final class Waits {
		private static final int LOOKS = 5;
		private int seen;

		// true while it waits, and once more after that
		boolean look(Thread.@Nullable State state) {
			if (state == Thread.State.WAITING || state == Thread.State.TIMED_WAITING) return ++seen >= LOOKS;
			boolean over = seen >= LOOKS;
			seen = 0;
			return over;
		}
	}

	private ConnectionGuard() {}

	public static void pauseMonitoring() {
		WATCHDOG.frame(null, 0);
		pauseFrames();
	}

	// Keeps watching the connection, since it can freeze before the first frame of this screen.
	public static void onLoadingScreen() {
		loading = true;
		WATCHDOG.touch(System.nanoTime());
		pauseFrames();
	}

	private static void pauseFrames() {
		RECOVERY.frame(null, 0);
		watchGame = false;
		lastFrameNanos = -1;
		FRAMES.pause();
		slowFrames = 0;
	}

	public static void onLogin(Connection connection) {
		FreezeGuard.onLogin();
		entityCount = 0;
		FRAMES.clear();
		latest = EMPTY;
		reported = false;
		// it can freeze before the first frame in the world already
		Minecraft mc = Minecraft.getInstance();
		if (mc.isWindowActive() && !mc.isLocalServer()) watchLoading(connection, System.nanoTime());
	}

	private static void watchLoading(@Nullable Connection connection, long now) {
		renderThread = Thread.currentThread();
		loading = true;
		WATCHDOG.frame(connection, now);
	}

	// called at the start of every frame on the render thread
	public static void onFrame(Minecraft mc) {
		FreezeGuard.newFrame(mc);
		HoldToLeave.newFrame(mc);
		ClientPacketListener listener = mc.getConnection();
		if (mc.level == null || listener == null || mc.gui.overlay() instanceof LoadingOverlay) {
			pauseMonitoring();
			return;
		}

		long now = System.nanoTime();
		boolean remote = !mc.isLocalServer();
		if (mc.gui.screen() instanceof LevelLoadingScreen || mc.gui.screen() instanceof ProgressScreen) {
			pauseMonitoring();
			if (remote) latest = diagnostics();
			watchLoading(remote && mc.isWindowActive() ? listener.getConnection() : null, now);
			return;
		}
		// Other windows can slow the game down, so don't disconnect for that. It still gets unstuck.
		if (!mc.isWindowActive()) {
			pauseMonitoring();
			renderThread = Thread.currentThread();
			RECOVERY.frame(true, now);
			watchGame = remote;
			return;
		}
		// the new frame first, or a slow one while loading could count with the shorter limit
		WATCHDOG.frame(remote ? listener.getConnection() : null, now);
		loading = false;
		renderThread = Thread.currentThread();
		RECOVERY.frame(true, now);
		watchGame = remote;
		double frameMs = lastFrameNanos < 0 ? 0 : (now - lastFrameNanos) / 1e6;
		lastFrameNanos = now;
		FRAMES.add(frameMs, mc.getFramerateLimitTracker().getFramerateLimit());
		entityCount = mc.level.getEntityCount();
		if (remote && Config.freezeDisconnect) latest = diagnostics();

		if (!Config.lowFpsDisconnect || !remote || !FRAMES.isSlow(frameMs, Config.lowFpsFrameMs)) {
			slowFrames = 0;
		} else if (++slowFrames >= Config.lowFpsFrames) {
			slowFrames = 0;
			kick(mc, I18n.get("crashcushion.fps", FrameTimes.fps(Config.lowFpsFrameMs), Config.lowFpsFrames));
		}
	}

	// slow frames while lots of entities are loaded: let the queue hold new ones
	public static boolean holdEntities() {
		return entityCount > PAUSE_MIN_ENTITIES && FRAMES.averageBelow(Config.entityPauseBelowFps);
	}

	// Only numbers from this mod go in the log: no chat, packet contents, items or addresses.
	private static Diagnostics diagnostics() {
		return new Diagnostics(entityCount, EntityQueue.queued(),
			new Alert.Blocks(BlockEntityGuard.hidden(), BlockEntityGuard.pendingUpdates()), FRAMES.snapshot());
	}

	private static void report(String why, Diagnostics info) {
		reported = true;
		CrashCushion.LOGGER.warn("{}. Entities loaded: {}, waiting to spawn: {}. Block updates waiting: {}. Last frames in ms: {}. Limits hit in the last 30s: {}",
			why, info.loaded, info.queued, info.blocks.pending(), info.frames.summary(), Alert.recent(REPORT_MS, info.blocks));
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
		if (local || reported || Alert.recent(REPORT_MS).equals("none")) return;
		report("Connection ended while limits were being hit", diagnostics());
	}

	// joining or playing
	public static void onListener(Connection connection) {
		if (current.get() == connection) return;
		current = new WeakReference<>(connection);
		closedFor = null;
		DialogGuard.forgetBlocked();
		FreezeGuard.forgetAttempts();
		joinedAt = System.currentTimeMillis();
	}

	public static boolean connected() {
		Connection connection = current.get();
		return connection != null && connection.isConnected();
	}

	public static boolean remote() {
		Connection connection = current.get();
		return connection != null && connection.isConnected() && !connection.isMemoryConnection();
	}

	// The disconnect screen says that it was us, and why.
	public static void close(Connection connection, Component reason) {
		closedFor = reason;
		connection.disconnect(reason);
	}

	public static boolean closed(Component reason) {
		return reason == closedFor;
	}

	// If the server was gone before we could close it, vanilla has nothing to say.
	public static DisconnectionDetails explain(DisconnectionDetails details) {
		Component ours = closedFor;
		return ours != null && details.reason().equals(Component.translatable("multiplayer.disconnect.generic"))
			? new DisconnectionDetails(ours) : details;
	}

	private static Component why(Component reason, Alert.Blocks blocks) {
		// not from the last server
		String before = Alert.recentMessages(Math.min(REPORT_MS, System.currentTimeMillis() - joinedAt), blocks);
		return before == null ? reason : reason.copy().append("\n\n").append(Component.translatable("crashcushion.before", before));
	}

	// Vanilla goes to the server list without saying anything.
	public static void kick(Minecraft mc, String reason) {
		if (disconnecting) return;
		disconnecting = true;
		try {
			Diagnostics info = diagnostics();
			Component message = why(Component.literal(reason), info.blocks);
			report("Disconnecting: " + reason, info);
			FreezeGuard.finish(() -> leave(mc, message));
		} finally {
			disconnecting = false;
		}
	}

	private static void leave(Minecraft mc, Component message) {
		boolean stopped = PackLoad.stop(mc);
		if (mc.level != null) {
			mc.disconnectFromWorld(message);
			mc.gui.setScreen(new DisconnectedScreen(mc.gui.screen(), Component.translatable("crashcushion.kicked"), message));
		} else {
			Connection connection = current.get();
			if (connection != null && connection.isConnected()) {
				close(connection, message);
				connection.handleDisconnection();
			}
		}
		if (stopped) PackLoad.again(mc);
	}

	// If the game thread is stuck, close the socket from here so the server stops sending whatever is
	// freezing us, and have FreezeGuard get the thread out so the menu can come back.
	public static void startWatchdog() {
		Thread.ofPlatform().daemon().name("Crash Cushion watchdog").start(() -> {
			while (true) {
				try {
					Thread.sleep(POLL_MS);
					checkFrozen();
				} catch (InterruptedException e) {
					return;
				} catch (Throwable e) { // running out of memory too, it has to keep watching
					CrashCushion.LOGGER.warn("Freeze disconnect failed", e);
				}
			}
		});
	}

	// Windows stops the game while you drag its window or hold the title bar. That isn't a freeze, unless the game
	// is doing something with a key or click in there.
	static boolean waitsForWindow(StackTraceElement[] stack) {
		for (StackTraceElement call : stack) {
			String name = call.getClassName();
			if (name.startsWith("org.lwjgl.") || name.startsWith("java.") || name.startsWith("jdk.")) continue;
			return name.equals("com.mojang.blaze3d.systems.RenderSystem") || name.equals("com.mojang.blaze3d.platform.SDLEventHandler");
		}
		return false;
	}

	// Iris does this when you change dimension or shaders, and it can take a while. No server can make it.
	static boolean compilesShaders(StackTraceElement[] stack) {
		return Arrays.stream(stack).anyMatch(call -> call.getClassName().startsWith("net.irisshaders.iris.")
			&& SHADER_WORK.contains(call.getMethodName()));
	}

	private static boolean checkShaders(long now) {
		if (!IRIS || !compiling && !RECOVERY.waiting(now, SHADER_CHECK_NANOS) && !WATCHDOG.waiting(now, SHADER_CHECK_NANOS)) return false;
		compiling = compilesShaders(stuckStack());
		return compiling;
	}

	// This thread didn't run either, so the PC was asleep or something stopped the whole game.
	static boolean paused(long lastPoll, long now) {
		return lastPoll != 0 && now - lastPoll > PAUSED_NANOS;
	}

	// Shorter than that, but it still can't tell how long the frame really took.
	static boolean late(long lastPoll, long now) {
		return lastPoll != 0 && now - lastPoll > LATE_NANOS;
	}

	// 0 is off, also while the game waits
	static int limit(boolean loading) {
		return loading ? Config.joiningFreezeSeconds : Config.freezeWatchdogSeconds;
	}

	private static void checkFrozen() {
		long frame = FreezeGuard.frame();
		long now = System.nanoTime();
		if (notFrozen(now)) {
			FreezeGuard.notStuck();
			RECOVERY.touch(now);
			WATCHDOG.touch(now);
			return;
		}
		Thread game = renderThread;
		if (WAITS.look(game == null ? null : game.getState())) {
			// Stopping it doesn't work and would only break what comes after.
			FreezeGuard.notStuck();
			RECOVERY.touch(now); // however long it takes
			WATCHDOG.waits(now, limit(loading));
		}
		if (Config.recoverRendering) recover(frame, now);
		if (Config.freezeDisconnect) closeIfFrozen(frame, now);
	}

	// There's no new frame, but for a reason that isn't a freeze.
	private static boolean notFrozen(long now) {
		boolean paused = paused(lastPoll, now);
		if (late(lastPoll, now)) RECOVERY.touch(now);
		lastPoll = now;
		return paused || RenderSystem.isFrozenAtPollEvents() && waitsForWindow(stuckStack()) || checkShaders(now);
	}

	// Gets the game thread out of what it's stuck on, without leaving the server.
	private static void recover(long frame, long now) {
		StackTraceElement[] stack = null;
		boolean recovering = false;
		if (RECOVERY.expired(now, Config.recoverSeconds) != null) {
			stack = stuckStack(); // before it's stopped
			recovering = FreezeGuard.recover(frame);
		}
		// Always, it counts how long the same thing takes. In singleplayer that's often you, like pasting a big build.
		if (FreezeGuard.stuckInGame(Config.recoverSeconds * 1000 / POLL_MS) && watchGame && !recovering) {
			stack = stuckStack();
			recovering = FreezeGuard.recoverGame();
		}
		if (recovering) {
			CrashCushion.LOGGER.warn("No frame for {}s, trying to recover", Config.recoverSeconds);
			logStack(stack);
		}
	}

	private static void closeIfFrozen(long frame, long now) {
		Connection connection = WATCHDOG.expired(now, limit(loading));
		if (connection == null) return;
		var owner = connection.getPacketListener();
		int seconds = Math.max(limit(loading), WATCHDOG.secondsWithoutFrame(now));
		StackTraceElement[] stack = stuckStack();
		Diagnostics info = latest;
		Component message = why(Component.translatable("crashcushion.freeze", seconds), info.blocks);
		// Closing the socket can bring up the disconnect screen right away.
		try {
			report(connection.isConnected() ? "Closing server connection after " + seconds + "s without a frame"
				: "The server is gone and there was no frame for " + seconds + "s, going back to the menu", info);
		} finally {
			if (current.get() == connection && connection.getPacketListener() == owner) {
				close(connection, message);
				Minecraft mc = Minecraft.getInstance();
				mc.execute(() -> {
					if (owner != null && mc.getConnection() == owner && !connection.isConnected()) connection.handleDisconnection();
				});
				FreezeGuard.leave(frame);
			}
		}
		logStack(stack);
	}

	// It's running again, so the time it was stuck doesn't count towards disconnecting.
	public static void recovered() {
		WATCHDOG.touch(System.nanoTime());
		lastFrameNanos = -1;
	}
}
