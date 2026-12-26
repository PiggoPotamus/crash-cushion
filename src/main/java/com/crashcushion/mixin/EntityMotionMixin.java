package com.crashcushion.mixin;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.crashcushion.guard.PacketGuard;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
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
		if ((Object) this == Minecraft.getInstance().player) Alert.PACKET.hit();
	}

	@Inject(method = "setPosRaw", at = @At("HEAD"), cancellable = true)
	private void crashcushion$position(double x, double y, double z, CallbackInfo ci) {
		if (!PacketGuard.badPosition(x, y, z) || !crashcushion$guarded()) return;
		Alert.PACKET.hit();
		ci.cancel();
	}

	@ModifyVariable(method = "setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V", at = @At("HEAD"), argsOnly = true)
	private Vec3 crashcushion$motion(Vec3 motion) {
		if (!PacketGuard.badMotion(motion) || !crashcushion$guarded()) return motion;
		crashcushion$warn();
		return PacketGuard.limitMotion(motion, deltaMovement);
	}

	@ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true)
	private Vec3 crashcushion$move(Vec3 delta) {
		if (PacketGuard.isShort(delta) || !crashcushion$guarded()) return delta;
		Entity self = (Entity) (Object) this;
		Vec3 limited = PacketGuard.limitMove(self.getBoundingBox(), delta);
		if (limited == delta) return delta;
		crashcushion$warn();
		setDeltaMovement(PacketGuard.limitMove(self.getBoundingBox(), deltaMovement));
		return limited;
	}
}
