package com.crashcushion.mixin.block;

import com.crashcushion.guard.recover.FreezeGuard;
import net.minecraft.world.level.BlockCollisions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// see FreezeGuard. Runs for every group of blocks something might bump into
@Mixin(BlockCollisions.class)
public abstract class CheckCollisionMixin {
	@Inject(method = "computeNext", at = @At("HEAD"))
	private void crashcushion$check(CallbackInfoReturnable<Object> cir) {
		FreezeGuard.check();
	}
}
