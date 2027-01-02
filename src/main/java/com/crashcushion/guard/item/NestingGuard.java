package com.crashcushion.guard.item;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.google.common.util.concurrent.ExecutionError;
import com.google.common.util.concurrent.Uninterruptibles;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

// Items inside items inside items. Saved data can only be 512 deep, but items in packets aren't saved data and
// have no limit. A thousand bundles in each other arrive fine and are only 7 KB, but comparing two of them runs
// out of stack and closes the game. Clicking one does that at a few hundred already.
public final class NestingGuard {
	public static final class TooDeep extends IllegalStateException {
		public TooDeep(Throwable cause) {
			super("Packet is nested too deeply", cause);
		}
	}

	public static final int MAX_DEPTH = 100; // about 170 fit in saved data

	private static final long DEEP_STACK = 1 << 28; // only the part that's used takes memory

	private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);

	private NestingGuard() {}

	// It still has to read everything, or the rest of the packet would be garbage.
	public static StreamCodec<RegistryFriendlyByteBuf, DataComponentPatch> limit(StreamCodec<RegistryFriendlyByteBuf, DataComponentPatch> codec) {
		return new StreamCodec<>() {
			@Override
			public DataComponentPatch decode(RegistryFriendlyByteBuf buffer) {
				int[] depth = DEPTH.get();
				depth[0]++;
				try {
					boolean limited = Config.itemFixes;
					DataComponentPatch components = limited && depth[0] == MAX_DEPTH + 1 && !plain(buffer)
						? readDeep(codec, buffer) : codec.decode(buffer);
					if (depth[0] <= MAX_DEPTH || components.isEmpty() || !limited) return components;
					Alert.PACKET.hit(Why.NESTED_ITEMS);
					return DataComponentPatch.EMPTY;
				} finally {
					depth[0]--;
				}
			}

			@Override
			public void encode(RegistryFriendlyByteBuf buffer, DataComponentPatch components) {
				codec.encode(buffer, components);
			}
		};
	}

	// two zeros: nothing added and nothing removed. Not worth a thread
	private static boolean plain(RegistryFriendlyByteBuf buffer) {
		int at = buffer.readerIndex();
		return buffer.readableBytes() >= 2 && buffer.getByte(at) == 0 && buffer.getByte(at + 1) == 0;
	}

	// Reading the rest can run out of stack too, and then you'd be disconnected every time you see the item.
	private static DataComponentPatch readDeep(StreamCodec<RegistryFriendlyByteBuf, DataComponentPatch> codec,
			RegistryFriendlyByteBuf buffer) {
		DataComponentPatch[] read = {null};
		Throwable[] failed = {null};
		Thread thread = new Thread(null, () -> {
			DEPTH.get()[0] = MAX_DEPTH + 1;
			try {
				read[0] = codec.decode(buffer);
			} catch (Throwable e) {
				failed[0] = e;
			}
		}, "Crash Cushion nested items", DEEP_STACK);
		thread.setDaemon(true);
		thread.start();
		Uninterruptibles.joinUninterruptibly(thread); // nothing else may touch the buffer until it's done
		if (failed[0] instanceof RuntimeException e) throw e;
		if (failed[0] instanceof Error e) throw e;
		return read[0];
	}

	// caches wrap it in an error of their own
	public static boolean outOfStack(Throwable e) {
		while (e instanceof ExecutionError && e.getCause() != null) e = e.getCause();
		return e instanceof StackOverflowError;
	}
}
