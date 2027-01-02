package com.crashcushion.guard.world;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import java.util.Arrays;
import java.util.Iterator;
import net.minecraft.util.BitStorage;

// Broken or oversized chunk data.
public final class ChunkGuard {
	public static final int MAX_VIEW_DISTANCE = 128;
	private static final int LIGHT_BYTES = 2048;

	private ChunkGuard() {}

	public static int limitViewDistance(int requested) {
		if (requested <= MAX_VIEW_DISTANCE) return requested;
		Alert.PACKET.hit(Why.VIEW_DISTANCE);
		return MAX_VIEW_DISTANCE;
	}

	// The light of a chunk is used later, outside of the packet, so a bad one crashes the game
	// instead of only disconnecting. Missing parts become dark.
	public static byte[] nextLight(Iterator<byte[]> light) {
		byte[] bytes = light.hasNext() ? light.next() : new byte[0];
		if (bytes.length == LIGHT_BYTES) return bytes;
		Alert.PACKET.hit(Why.CHUNK);
		return Arrays.copyOf(bytes, LIGHT_BYTES);
	}

	// Every number has to be in the chunk's list. The first one in the list replaces the others.
	public static void fixChunkNumbers(BitStorage numbers, int listed) {
		if (!Config.vanillaCrashFixes) return;
		// nothing to replace them with. An error here only disconnects
		if (listed <= 0) throw new IllegalArgumentException("Chunk without any blocks in its list");
		if (listed >= 1 << numbers.getBits()) return; // no number is that high
		if (!maybeAbove(numbers.getRaw(), numbers.getBits(), listed)) return;
		boolean bad = false;
		for (int i = 0; i < numbers.getSize(); i++) {
			if (numbers.get(i) < listed) continue;
			numbers.set(i, 0);
			bad = true;
		}
		if (bad) Alert.PACKET.hit(Why.CHUNK);
	}

	// Checks all the numbers in one long at once, since this runs for every part of every chunk. Can be
	// wrong about the unused end of the last long, so true only means it's worth a closer look.
	static boolean maybeAbove(long[] raw, int bits, int listed) {
		long ones = 0;
		for (int i = 0; i + bits <= 64; i += bits) ones |= 1L << i;
		int half = 1 << bits - 1;
		long top = ones * half;
		long low = ones * (half - 1);
		// Adding this to the lower bits reaches the top bit exactly when they are too high.
		boolean highList = listed > half;
		long add = ones * (highList ? 2 * half - listed : half - listed);
		long found = 0;
		for (long numbers : raw) {
			long over = (numbers & low) + add;
			found |= highList ? over & numbers : over | numbers;
		}
		return (found & top) != 0;
	}
}
