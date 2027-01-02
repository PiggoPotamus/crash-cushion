package com.crashcushion.guard.entity;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;

// The ground shadow under an entity looks at every block in (2 * radius + 1)^2 * depth, every frame.
// Depth grows with shadow strength, which displays can set to anything: a huge strength at the max
// radius of 32 is about 140,000 blocks per display per frame. Strength is capped (past 2 it only
// makes the shadow reach deeper), and the blocks checked per frame are budgeted.
public final class ShadowGuard {
	private static final float MAX_STRENGTH = 4;
	private static int blocksLeft = Integer.MAX_VALUE;

	private ShadowGuard() {}

	public static void newPass() {
		blocksLeft = Config.shadowBlocksPerFrame;
	}

	public static float strength(float strength) {
		return Config.shadowGuard && strength > MAX_STRENGTH ? MAX_STRENGTH : strength;
	}

	// the radius to use, 0 = no shadow this frame
	public static float radius(float radius, float strength, double distanceSq) {
		if (!Config.shadowGuard || !(radius > 0)) return radius;
		float pow = (float) ((1.0 - distanceSq / 256.0) * strength(strength));
		if (!(pow > 0)) return radius; // too far away, vanilla skips it
		float r = Math.min(radius, 32);
		double side = 2 * r + 2;
		int cost = (int) (side * side * (Math.max(0, Math.min(pow * 2 - 1, r)) + 2));
		if (cost > blocksLeft) {
			Alert.SHADOW.hit(Why.SHADOWS);
			return 0;
		}
		blocksLeft -= cost;
		return radius;
	}
}
