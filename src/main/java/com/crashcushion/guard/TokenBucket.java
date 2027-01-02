package com.crashcushion.guard;

// Rate limit that allows bursts: holds up to `capacity` tokens and refills at `perSecond`.
// Starts full. The limits are passed in each time because the settings can change while playing.
public final class TokenBucket {
	private double tokens = Double.MAX_VALUE;
	private long refilled = System.nanoTime();

	public void refill(double capacity, double perSecond) {
		long now = System.nanoTime();
		tokens = Math.min(capacity, tokens + (now - refilled) / 1e9 * perSecond);
		refilled = now;
	}

	public double available() {
		return tokens;
	}

	public void take(double amount) {
		tokens -= amount;
	}

	public boolean tryTake(double capacity, double perSecond) {
		refill(capacity, perSecond);
		if (tokens < 1) return false;
		tokens--;
		return true;
	}

	public void reset() {
		tokens = Double.MAX_VALUE;
	}
}
