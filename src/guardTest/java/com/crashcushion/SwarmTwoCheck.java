package com.crashcushion;

import com.crashcushion.guard.PacketGuard;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class SwarmTwoCheck {
	public static void run() {
		AABB player = new AABB(0, 0, 0, 0.6, 1.8, 0.6);
		AABB horse = new AABB(0, 0, 0, 1.4, 1.6, 1.4);
		// everything you do without operator, and far more, stays exactly the same
		for (AABB box : new AABB[]{player, horse}) for (float step : new float[]{0.6f, 1, 3, 10}) for (double speed : new double[]{0.1, 0.5, 4, 16}) {
			Vec3 move = new Vec3(speed, -speed, speed);
			assert PacketGuard.limitMove(box, move, step) == move : box + " " + step + " " + speed;
		}
		Vec3 far = PacketGuard.limitMove(player, new Vec3(700, -0.08, 700), 10);
		assert far.x > 16 && far.x < 40 && far.x == far.z : far;
		// a big one with a high step height can still move
		assert PacketGuard.limitMove(new AABB(0, 0, 0, 64, 64, 64), new Vec3(1, 0, 1), 10).x == 1;
		assert !Double.isNaN(PacketGuard.limitMove(player, new Vec3(Double.NaN, 0, 0), 1).x);

		float[] heights = new float[80];
		for (int i = 0; i < 80; i++) heights[i] = i / 8f;
		assert PacketGuard.limitSteps(heights, 0) == heights && PacketGuard.limitSteps(heights, 400) == heights;
		float[] fewer = PacketGuard.limitSteps(heights, 16_384);
		assert fewer.length == 2 && fewer[1] == heights[1];
		assert PacketGuard.limitSteps(heights, 1_000_000).length == 1 && PacketGuard.limitSteps(new float[0], 1_000_000).length == 0;

		long start = System.currentTimeMillis();
		for (int i = 0; i <= 11_000; i += 1000) Alert.STRUCTURE.hitAt(start + i);
		assert Alert.STRUCTURE.visible(start + 9999) && !Alert.STRUCTURE.visible(start + 11_000);
		Alert.leftServer();
	}
}
