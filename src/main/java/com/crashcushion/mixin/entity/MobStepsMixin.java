package com.crashcushion.mixin.entity;

import com.crashcushion.config.Config;
import java.util.LinkedList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 26.3 keeps the places a mob still has to walk to and goes through all of them every tick. A step that takes
// forever holds up the rest. The mob still ends up where it should without the ones that are too much.
@Mixin(targets = "net.minecraft.world.entity.SteppedInterpolationHandler$InterpolationData")
public abstract class MobStepsMixin {
	@Unique private static final int MAX_STEPS = 1024;

	@Shadow @Final private LinkedList<?> remainingSteps;

	@Inject(method = "addStep", at = @At("HEAD"), cancellable = true)
	private void crashcushion$limit(CallbackInfo ci) {
		if (Config.vanillaCrashFixes && remainingSteps.size() >= MAX_STEPS) ci.cancel();
	}
}
