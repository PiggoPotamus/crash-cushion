package com.crashcushion.guard.entity;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import java.util.Set;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;

// Angles from the server are checked against the limit in the settings before they are used. Angles
// an entity already has are only repaired when the game could no longer calculate with them.
public final class RotationGuard {
	// Above this a float has no room left for small turns. It is also the highest limit in the settings.
	private static final float LARGEST = 1_000_000;

	private RotationGuard() {}

	private static boolean allowed(float angle) {
		return Float.isFinite(angle) && Math.abs(angle) <= Config.rotationMax;
	}

	public static boolean reject(float yaw, float pitch) {
		if (!Config.rotationFix || allowed(yaw) && allowed(pitch)) return false;
		Alert.ROTATION.hit(Why.TURN);
		return true;
	}

	// One bad angle cancels the whole turn. The position and motion of the teleport stay as they are.
	public static PositionMoveRotation sanitize(PositionMoveRotation base, PositionMoveRotation change, Set<Relative> flags) {
		if (!reject(change.yRot(), change.xRot())) return change;
		float yaw = flags.contains(Relative.Y_ROT) ? 0 : base.yRot();
		float pitch = flags.contains(Relative.X_ROT) ? 0 : base.xRot();
		return new PositionMoveRotation(change.position(), change.deltaMovement(), yaw, pitch);
	}

	// The same direction as a number the game can work with. NaN has no direction, so keep the last one.
	public static float usable(float angle, float last) {
		if (!Float.isFinite(angle)) return Float.isFinite(last) ? last % 360 : 0;
		return Math.abs(angle) > LARGEST ? angle % 360 : angle;
	}

	// The last angle, moved by full turns until it is within half a turn of the current one. Vanilla
	// gets there by adding 360 over and over. This is the same answer in one step.
	public static float unwind(float angle, float last) {
		if (!Float.isFinite(last)) return angle;
		double turned = (double) angle - last;
		return turned >= -180 && turned < 180 ? last : (float) (angle - Mth.wrapDegrees(turned));
	}
}
