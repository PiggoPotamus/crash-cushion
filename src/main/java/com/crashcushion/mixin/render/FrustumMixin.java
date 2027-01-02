package com.crashcushion.mixin.render;

import com.crashcushion.config.Config;
import com.crashcushion.guard.entity.MoveGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

// This moves the camera back 4 blocks at a time until everything around it is in view. Very far away
// the numbers are too big for 4 blocks to change anything, so it never ends.
@Mixin(Frustum.class)
public abstract class FrustumMixin {
	@Shadow private double camX;
	@Shadow private double camY;
	@Shadow private double camZ;

	@WrapMethod(method = "offsetToFullyIncludeCameraCube")
	private Frustum crashcushion$farAway(int cubeSize, Operation<Frustum> original) {
		if (Config.vanillaCrashFixes && MoveGuard.badPosition(camX, camY, camZ)) return (Frustum) (Object) this;
		return original.call(cubeSize);
	}
}
