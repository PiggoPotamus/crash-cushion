package com.crashcushion.mixin.entity;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.entity.CrowdGuard;
import com.crashcushion.guard.entity.MoveGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A NaN or far away position makes the camera, shadow or block lookups loop forever, and moving
// checks every block on the way, so a big enough push does too. Teleports, vehicles, spawns,
// explosions and pushes adding up all end up in these three methods.
@Mixin(Entity.class)
public abstract class EntityMotionMixin {
	@Shadow private Level level;
	@Shadow private Vec3 deltaMovement;

	@Shadow public abstract void setDeltaMovement(Vec3 motion);

	@Unique
	private boolean crashcushion$guarded() {
		return Config.teleportGuard && level != null && level.isClientSide();
	}

	// Only for yourself. Minecarts inside each other push each other to infinite speed all the time.
	@Unique
	private void crashcushion$warn() {
		if ((Object) this == Minecraft.getInstance().player) Alert.PACKET.hit(Why.TELEPORT);
	}

	@Inject(method = "setPosRaw", at = @At("HEAD"), cancellable = true)
	private void crashcushion$position(double x, double y, double z, CallbackInfo ci) {
		if (!MoveGuard.badPosition(x, y, z) || !crashcushion$guarded()) return;
		Alert.PACKET.hit(Why.TELEPORT);
		ci.cancel();
	}

	@ModifyVariable(method = "setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V", at = @At("HEAD"), argsOnly = true)
	private Vec3 crashcushion$motion(Vec3 motion) {
		if (!MoveGuard.badMotion(motion) || !crashcushion$guarded()) return motion;
		crashcushion$warn();
		return MoveGuard.limitMotion(motion, deltaMovement);
	}

	// Fireworks that fly into a wall try again every tick, however many there are.
	@WrapMethod(method = "move")
	private void crashcushion$limitWork(MoverType type, Vec3 move, Operation<Void> original) {
		if (!level.isClientSide()) {
			original.call(type, move);
			return;
		}
		Entity self = (Entity) (Object) this;
		double blocks = MoveGuard.crossed(self.getBoundingBox(), move);
		if (!CrowdGuard.skip(self, blocks)) CrowdGuard.work(blocks, () -> original.call(type, move));
	}

	@ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true)
	private Vec3 crashcushion$move(Vec3 delta) {
		if (!crashcushion$guarded()) return delta;
		Entity self = (Entity) (Object) this;
		Vec3 limited = MoveGuard.limitMove(self.getBoundingBox(), delta, self.maxUpStep());
		if (limited == delta) return delta;
		crashcushion$warn();
		setDeltaMovement(MoveGuard.limitMove(self.getBoundingBox(), deltaMovement, self.maxUpStep()));
		return limited;
	}

	@WrapOperation(
		method = "collide",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;collectCandidateStepUpHeights(Lnet/minecraft/world/phys/AABB;Ljava/util/List;FF)[F"
		)
	)
	private float[] crashcushion$steps(AABB box, List<VoxelShape> blocks, float highest, float skip, Operation<float[]> original) {
		float[] heights = original.call(box, blocks, highest, skip);
		return crashcushion$guarded() ? MoveGuard.limitSteps(heights, blocks.size()) : heights;
	}
}
