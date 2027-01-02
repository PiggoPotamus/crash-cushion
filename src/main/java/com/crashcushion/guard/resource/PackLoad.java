package com.crashcushion.guard.resource;

import com.crashcushion.CrashCushion;
import com.crashcushion.config.Config;
import com.crashcushion.guard.network.ConnectionGuard;
import com.crashcushion.mixin.resource.DownloadedPackSourceAccessor;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.ReloadInstance;
import org.jspecify.annotations.Nullable;

// The game loading its resource packs. A server can send one that takes forever or doesn't work.
public final class PackLoad {
	private static final long SLOW_NANOS = 10_000_000_000L;

	static final class Load {
		final AtomicLong text = new AtomicLong();
		final AtomicLong pixels = new AtomicLong();
		final AtomicLong frames = new AtomicLong();
		final long started = System.nanoTime();
		final boolean server;
		final boolean notYours; // the pack of your own world isn't from a server
		final boolean online; // not from a singleplayer world that's opening, that one waits for its pack
		final boolean retry;
		volatile boolean stopped;
		volatile @Nullable ReloadInstance reload;

		Load(boolean server, boolean notYours, boolean retry) {
			this.server = server;
			this.notYours = notYours;
			this.online = server && ConnectionGuard.connected();
			this.retry = retry;
		}

		void run(Runnable task) {
			Load before = WORK.get();
			WORK.set(this);
			try {
				task.run();
			} finally {
				if (before == null) WORK.remove();
				else WORK.set(before);
			}
		}

		Executor wrap(Executor executor) {
			return task -> executor.execute(() -> {
				if (!stopped) run(task);
			});
		}
	}

	private static final ThreadLocal<Load> WORK = new ThreadLocal<>();

	private static volatile @Nullable Load current;
	private static boolean retry;

	private PackLoad() {}

	// Singleplayer worlds use this too, and can come with broken packs.
	public static boolean fromServer(String packId) {
		return packId.startsWith("server/");
	}

	public static ReloadInstance start(List<PackResources> packs, Executor background, Executor game,
			BiFunction<Executor, Executor, ReloadInstance> start) {
		boolean fromServer = packs.stream().anyMatch(pack -> fromServer(pack.packId()));
		boolean notYours = packs.stream().anyMatch(pack -> PackLimits.notYours(pack.location()));
		Load load = new Load(fromServer, notYours, retry);
		retry = false;
		current = load;
		try {
			load.run(() -> load.reload = start.apply(load.wrap(background), load.wrap(game)));
			ReloadInstance reload = load.reload;
			reload.done().whenComplete((done, error) -> ZipIndex.forget());
			return reload;
		} catch (Throwable error) {
			load.stopped = true;
			if (current == load) current = null;
			throw error;
		}
	}

	// A worker from the last reload can still be running.
	static @Nullable Load owner() {
		Load worker = WORK.get();
		if (worker != null) return worker;
		Load load = current;
		return loading(load) ? load : null;
	}

	private static boolean loading(@Nullable Load load) {
		if (load == null || load.stopped) return false;
		ReloadInstance reload = load.reload;
		return reload == null || !reload.isDone();
	}

	// The server can be gone already while its pack still loads.
	public static boolean loadingOnline() {
		Load load = current;
		return loading(load) && load.online;
	}

	// so long that you may want to leave
	public static boolean slow() {
		Load load = current;
		return loading(load) && System.nanoTime() - load.started > SLOW_NANOS;
	}

	// For leaving while it's still loading. Call again() after.
	public static boolean stop(Minecraft mc) {
		Load load = current;
		if (!loading(load) || !(mc.gui.overlay() instanceof LoadingOverlay)) return false;
		load.stopped = true;
		mc.getDownloadedPackSource().onRecoveryFailure();
		mc.gui.setOverlay(null);
		return true;
	}

	// your own packs
	public static void again(Minecraft mc) {
		if (!(mc.gui.overlay() instanceof LoadingOverlay)) mc.reloadResourcePacks();
	}

	// When loading fails, vanilla turns off all of your own packs and saves that. Try without the server's first.
	public static boolean dropServerPacks(Minecraft mc, Throwable error) {
		Load load = current;
		if (!Config.packFixes || load == null || !load.server || load.retry) return false;
		CrashCushion.LOGGER.warn("Couldn't load the resource pack of the server, trying without it", error);
		retry = true;
		var source = mc.getDownloadedPackSource();
		if (((DownloadedPackSourceAccessor) source).crashcushion$pending() == null) {
			source.popAll(); // it was in use already, this loads everything again
		} else {
			source.onRecovery();
			mc.gui.setOverlay(null);
			mc.reloadResourcePacks();
		}
		SystemToast.addOrUpdate(mc.gui.toastManager(), SystemToast.SystemToastId.PACK_LOAD_FAILURE,
			Component.translatable("resourcePack.load_fail"), Component.translatable("crashcushion.serverpack"));
		return true;
	}
}
