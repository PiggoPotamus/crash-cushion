package com.crashcushion.guard;

import java.util.Arrays;

// Draws the nearest ones until the budget is used up. How far that reaches comes from the last frame.
public final class NearestBudget {
	private long[] seen = new long[256]; // (distance << 32) | cost, for this pass
	private int seenCount;
	private int cutoff = Integer.MAX_VALUE;
	private long total;
	private long budget;
	private long spent;
	private long spentOnShadows;
	private boolean started;

	// once a frame
	public void newFrame(long newBudget) {
		started = true;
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

	// every time the main view is drawn: start counting again
	public void newPass() {
		seenCount = 0;
		total = 0;
		spent = 0;
		spentOnShadows = 0;
	}

	// a quarter over at most, for when everything is equally far away or appears at once
	public boolean draw(double distanceSq, int cost) {
		return spend(distanceSq, cost, budget + budget / 4);
	}

	public boolean drawStrict(double distanceSq, int cost) {
		return spend(distanceSq, cost, budget);
	}

	private boolean spend(double distanceSq, int cost, long limit) {
		if (!started) return true; // nothing resets it, so it would hide everything forever
		if (cost > budget || budget <= 0) return false;
		// Nonnegative floats sort in the same order as their bit patterns.
		int distance = Float.floatToIntBits((float) Math.max(0, distanceSq));
		if (!DrawPass.main()) {
			if (distance > cutoff || spentOnShadows + cost > limit) return false;
			spentOnShadows += cost;
			return true;
		}
		if (seenCount == seen.length) seen = Arrays.copyOf(seen, seenCount * 2);
		seen[seenCount++] = ((long) distance << 32) | cost;
		total += cost;
		if (distance > cutoff || spent + cost > limit) return false;
		spent += cost;
		return true;
	}
}
