package com.crashcushion.mixin.entity;

import com.crashcushion.config.Config;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Armor stands look for minecarts to push each tick, going through every entity near them, so a pile of
// stands gets slower with the square of its size. Pushing does nothing on the client anyway.
@Mixin(ArmorStand.class)
public abstract class ArmorStandMixin {
	@Inject(method = "pushEntities", at = @At("HEAD"), cancellable = true)
	private void crashcushion$skipOnClient(CallbackInfo ci) {
		if (Config.entityGuard && ((ArmorStand) (Object) this).level().isClientSide()) ci.cancel();
	}
}
