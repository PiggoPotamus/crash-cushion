package com.crashcushion.mixin;

import com.crashcushion.Config;
import com.crashcushion.guard.RotationGuard;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Each tick vanilla lines up the old and new angles by adding 360 in a loop. With huge angles that
// takes forever, so do the same with arithmetic just before. The loops then have nothing left to do.
@Mixin(LivingEntity.class)
public abstract class LivingEntityRotationMixin {
	@Inject(method = "tick", at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiling/ProfilerFiller;push(Ljava/lang/String;)V", args = "ldc=rangeChecks", shift = At.Shift.AFTER))
	private void crashcushion$lineUpAngles(CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (!Config.rotationFix || !self.level().isClientSide()) return;
		float yaw = RotationGuard.usable(self.getYRot(), self.yRotO);
		if (yaw != self.getYRot()) self.setYRot(yaw);
		self.yRotO = RotationGuard.unwind(yaw, self.yRotO);

		float pitch = RotationGuard.usable(self.getXRot(), self.xRotO);
		if (pitch != self.getXRot()) self.setXRot(pitch);
		self.xRotO = RotationGuard.unwind(pitch, self.xRotO);

		self.yBodyRot = RotationGuard.usable(self.yBodyRot, self.yBodyRotO);
		self.yBodyRotO = RotationGuard.unwind(self.yBodyRot, self.yBodyRotO);

		self.yHeadRot = RotationGuard.usable(self.yHeadRot, self.yHeadRotO);
		self.yHeadRotO = RotationGuard.unwind(self.yHeadRot, self.yHeadRotO);
	}
}
