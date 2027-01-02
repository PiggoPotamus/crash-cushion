package com.crashcushion.guard.resource;

import com.google.common.collect.Multimap;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

// Things in a resource pack that can point at each other. If every step points at the next one twice, a few
// dozen steps are already billions.
public final class PackLoopGuard {
	public static final int MAX_FONT_PARTS = 4096;
	private static final int MAX_SOUNDS = 20_000; // looked at for one sound event, vanilla has 20 at most
	private static final int MAX_SOUND_DEPTH = 100;

	private static final class Count {
		private int depth;
		private int seen;
	}

	private static final ThreadLocal<Count> SOUNDS = ThreadLocal.withInitial(Count::new);

	private PackLoopGuard() {}

	// false = that's enough. Always call leaveSounds after.
	public static boolean enterSounds(int amount) {
		Count count = SOUNDS.get();
		if (count.depth++ == 0) count.seen = 0;
		count.seen += amount + 1;
		return count.seen <= MAX_SOUNDS && count.depth < MAX_SOUND_DEPTH;
	}

	public static void leaveSounds() {
		SOUNDS.get().depth--;
	}

	// The same answer as vanilla, but looks at everything only once.
	public static <K> boolean leadsTo(Multimap<K, K> dependencies, K goal, K start) {
		Set<K> seen = new HashSet<>();
		ArrayDeque<K> next = new ArrayDeque<>();
		next.add(start);
		seen.add(start);
		while (!next.isEmpty()) {
			for (K found : dependencies.get(next.poll())) {
				if (found.equals(goal)) return true;
				if (seen.add(found)) next.add(found);
			}
		}
		return false;
	}
}
