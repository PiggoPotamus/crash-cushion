package com.crashcushion.guard.world;

// A chunk section has to fit in the buffer that takes it to the graphics card. One that doesn't closes the game,
// or is tried again forever, so only what's too much is left out.
public final class SectionSize {
	public interface Builder {
		boolean crashcushion$full(int bytes);

		// 26.4 does it when it builds
		default void crashcushion$cut(boolean sorted) {}
	}

	public interface Buffer {
		long crashcushion$size();

		// leaves out what's between these
		void crashcushion$cut(long start, long end);
	}

	private static final int ORDER = 24; // bytes for each side, to sort what you can look through

	private static volatile int most;
	private static volatile int mostOrder;

	private SectionSize() {}

	// The game made its buffer. 26.1 has more of them, and the ones for the order are smaller.
	public static void made(int bytes) {
		most = Math.max(most, bytes);
		mostOrder = mostOrder == 0 ? bytes : Math.min(mostOrder, bytes);
	}

	public static int bytes() {
		int bytes = most;
		return bytes == 0 ? Integer.MAX_VALUE : bytes;
	}

	// How many sides fit, with what else has to be in there. The order goes in the same buffer if there's only one.
	public static int sides(int side, long rest, boolean sorted) {
		int bytes = bytes();
		boolean shared = mostOrder == most;
		long fit = (bytes - rest) / (sorted && shared ? side + ORDER : side);
		if (sorted && !shared) fit = Math.min(fit, mostOrder / ORDER);
		return (int) Math.max(0, fit);
	}
}
