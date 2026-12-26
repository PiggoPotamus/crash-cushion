package com.crashcushion.guard;

import java.util.Arrays;

// Use the previous pass to estimate how far the next frame can draw.
final class NearestBudget {
	private long[] seen = new long[256]; // (distance << 32) | cost, for this pass
	private int seenCount;
	private int cutoff = Integer.MAX_VALUE;
	private long total;
	private long budget;
	private long spent;

	// once a frame
	void newFrame(long newBudget) {
		budget = newBudget;
		cutoff = Integer.MAX_VALUE;
		if (total <= budget) return;

		Arrays.sort(seen, 0, seenCount);
		cutoff = -1;
		long sum = 0;
		for (int i = 0; i < seenCount; i++) {
			sum += (int) seen[i];
			if (sum > budget) break;
			cutoff = (int) (seen[i] >>> 32);
		}
	}

	// every level pass (shaders can add a shadow pass): start counting again
	void newPass() {
		seenCount = 0;
		total = 0;
		spent = 0;
	}

	// a quarter over at most, for when everything is equally far away or appears at once
	boolean draw(double distanceSq, int cost) {
		return spend(distanceSq, cost, budget + budget / 4);
	}

	boolean drawStrict(double distanceSq, int cost) {
		return spend(distanceSq, cost, budget);
	}

	private boolean spend(double distanceSq, int cost, long limit) {
		if (cost > budget || budget <= 0) return false;
		if (seenCount == seen.length) seen = Arrays.copyOf(seen, seenCount * 2);
		// Nonnegative floats sort in the same order as their bit patterns.
		int distance = Float.floatToIntBits((float) Math.max(0, distanceSq));
		seen[seenCount++] = ((long) distance << 32) | cost;
		total += cost;
		if (distance > cutoff || spent + cost > limit) return false;
		spent += cost;
		return true;
	}
}
