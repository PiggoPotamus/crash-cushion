package com.crashcushion.guard;

import com.crashcushion.Alert;
import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.server.packs.resources.ReloadInstance;

final class LifecycleChecks {
	static void run() throws Exception {
		reloads();
		frames();
		crowd();
	}

	private record Reload(CompletableFuture<Void> done) implements ReloadInstance {
		@Override
		public float getActualProgress() {
			return 0;
		}
	}

	private static void reloads() throws Exception {
		var started = new CompletableFuture<PackLoad.Load>();
		var resume = new CompletableFuture<Void>();
		var finished = new CompletableFuture<Void>();
		PackLoad.start(List.of(), Thread::startVirtualThread, Runnable::run, (background, game) -> {
			background.execute(() -> {
				var first = PackLoad.owner();
				started.complete(first);
				try {
					resume.join();
					assert PackLoad.owner() == first;
					PackLimits.text(PackLimits.file(true, new ByteArrayInputStream(new byte[3]))).readAllBytes();
					finished.complete(null);
				} catch (Throwable error) {
					finished.completeExceptionally(error);
				}
			});
			return new Reload(finished);
		});
		var first = started.get(5, TimeUnit.SECONDS);
		var header = ByteBuffer.allocate(24).putLong(0x89504E470D0A1A0AL).putLong(0).putInt(3).putInt(5);
		var picture = PackLimits.file(true, new ByteArrayInputStream(header.array()));
		first.stopped = true;
		var second = new Reload(new CompletableFuture<>());
		PackLoad.start(List.of(), Runnable::run, Runnable::run, (background, game) -> second);
		var next = PackLoad.owner();
		resume.complete(null);
		finished.get(5, TimeUnit.SECONDS);
		PackLimits.picture(picture).close();
		assert next != first && next.text.get() == 0 && next.pixels.get() == 0;
		assert first.text.get() == 3 && first.pixels.get() == 15;
		second.done.complete(null);
		try {
			PackLoad.start(List.of(), Runnable::run, Runnable::run, (background, game) -> {
				throw new IllegalStateException("setup");
			});
			throw new AssertionError("lost setup failure");
		} catch (IllegalStateException expected) {
			assert !PackLoad.loading() && PackLoad.owner() == null;
		}
	}

	private static void frames() throws Exception {
		var frames = new FrameTimes();
		frames.add(12, 60);
		var copy = frames.snapshot();
		Alert.BLOCK_UPDATES.hit();
		var blocks = new Alert.Blocks(0, 7);
		var read = CompletableFuture.runAsync(() -> {
			assert copy.summary().equals("12");
			assert Alert.recent(5000, blocks).contains("block_updates 7");
		});
		for (int i = 0; i < 100; i++) frames.add(i, 60);
		read.get(5, TimeUnit.SECONDS);
		assert copy.summary().equals("12");
		Alert.leftServer();
	}

	private static void crowd() throws Exception {
		var ticking = CrowdGuard.class.getDeclaredField("ticking");
		ticking.setAccessible(true);
		try {
			CrowdGuard.tick(() -> { throw new IllegalStateException("tick"); });
			throw new AssertionError("lost tick failure");
		} catch (IllegalStateException expected) {
			assert !ticking.getBoolean(null);
		}
	}
}
