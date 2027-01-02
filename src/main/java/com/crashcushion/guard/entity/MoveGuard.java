package com.crashcushion.guard.entity;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

// Positions, speeds and steps that are too big, and entities riding each other.
public final class MoveGuard {
	static final double MAX_COORDINATE = 3.2e7;
	private static final double MAX_MOTION = 1000;
	private static final double MAX_BLOCKS_CROSSED = 16384;
	private static final int MAX_STEP_WORK = 32768;
	private static final float MAX_AUTO_JUMP_SPEED = 8;
	private static final int MAX_MINECART_STEPS = 1024;
	private static final int MAX_PILE = 1000;
	static final int MAX_RIDERS = 2000; // big display models have around a thousand

	private MoveGuard() {}

	// Auto-jump looks at every block between you and where you are in 7 ticks. Speed 255 is about 5.
	public static float limitLookAhead(float speed) {
		return Config.teleportGuard ? Math.min(speed, MAX_AUTO_JUMP_SPEED) : speed;
	}

	public static boolean badPosition(Vec3 position) {
		return badPosition(position.x, position.y, position.z);
	}

	public static boolean badPosition(double x, double y, double z) {
		return !within(x, y, z, MAX_COORDINATE);
	}

	public static boolean badMotion(Vec3 motion) {
		return !within(motion.x, motion.y, motion.z, MAX_MOTION);
	}

	// Keeps the parts of a teleport that make sense. It has to be answered either way: the server
	// ignores your movement until it is.
	public static PositionMoveRotation sanitize(PositionMoveRotation before, PositionMoveRotation after) {
		if (!Config.teleportGuard) return after;
		boolean badPosition = badPosition(after.position());
		boolean badMotion = badMotion(after.deltaMovement());
		boolean badAngle = !Float.isFinite(after.yRot()) || !Float.isFinite(after.xRot());
		if (!badPosition && !badMotion && !badAngle) return after;
		Alert.PACKET.hit(Why.TELEPORT);
		return new PositionMoveRotation(badPosition ? before.position() : after.position(),
			badMotion ? limitMotion(after.deltaMovement(), before.deltaMovement()) : after.deltaMovement(),
			badAngle ? before.yRot() : after.yRot(), badAngle ? before.xRot() : after.xRot());
	}

	// slower, but still in the same direction
	public static Vec3 limitMotion(Vec3 motion, Vec3 current) {
		if (!Double.isFinite(motion.x) || !Double.isFinite(motion.y) || !Double.isFinite(motion.z)) {
			return badMotion(current) ? Vec3.ZERO : current;
		}
		double longest = Math.max(Math.abs(motion.x), Math.max(Math.abs(motion.y), Math.abs(motion.z)));
		if (longest <= MAX_MOTION) return motion;
		// dividing first, so the longest side is exactly the limit and isn't limited again
		return new Vec3(motion.x / longest * MAX_MOTION, motion.y / longest * MAX_MOTION, motion.z / longest * MAX_MOTION);
	}

	// Moving checks every block in the box around the whole path, so a long diagonal costs far more
	// than the same distance along one axis. The entity's own size is allowed on top of the limit.
	public static Vec3 limitMove(AABB box, Vec3 move, float stepHeight) {
		Vec3 limited = limitMotion(move, Vec3.ZERO);
		box = box.expandTowards(0, stepHeight, 0); // it looks that far up too
		double most = MAX_BLOCKS_CROSSED + crossed(box, Vec3.ZERO);
		for (int i = 0; i < 32 && crossed(box, limited) > most; i++) limited = limited.scale(0.75);
		return limited;
	}

	// Climbing tries the whole move again for each height of a block nearby. The lowest one that works is used.
	public static float[] limitSteps(float[] heights, int blocks) {
		if ((long) heights.length * blocks <= MAX_STEP_WORK) return heights;
		return Arrays.copyOf(heights, Math.min(heights.length, Math.max(1, MAX_STEP_WORK / blocks)));
	}

	public static double crossed(AABB box, Vec3 move) {
		return (box.getXsize() + Math.abs(move.x) + 1) * (box.getYsize() + Math.abs(move.y) + 1) * (box.getZsize() + Math.abs(move.z) + 1);
	}

	// false for NaN too: comparing with NaN is always false
	private static boolean within(double x, double y, double z, double max) {
		return Math.abs(x) <= max && Math.abs(y) <= max && Math.abs(z) <= max;
	}

	// The client goes through the steps from the start for every position it needs. Three are normal.
	public static boolean tooManySteps(int waiting, int added) {
		if (!Config.vanillaCrashFixes || waiting + added <= MAX_MINECART_STEPS) return false;
		Alert.PACKET.hit(Why.MINECART);
		return true;
	}

	// Entities that ride each other are ticked and searched one inside the other.
	public static boolean pileTooHigh(Entity rider, Entity vehicle) {
		if (!Config.vanillaCrashFixes) return false;
		// each one looks for itself in the list of all of them. You and what carries you still get on
		Player you = Minecraft.getInstance().player;
		if (vehicle.getPassengers().size() >= MAX_RIDERS && (you == null || you.getRootVehicle() != rider)) return stopPile();
		int height = 1;
		for (Entity below = vehicle; below != null; below = below.getVehicle()) {
			if (++height > MAX_PILE) return stopPile();
		}
		List<Entity> above = rider.getPassengers();
		while (!above.isEmpty()) {
			if (++height > MAX_PILE) return stopPile();
			above = above.stream().flatMap(entity -> entity.getPassengers().stream()).toList();
		}
		return false;
	}

	private static boolean stopPile() {
		Alert.PACKET.hit(Why.RIDERS);
		return true;
	}
}
