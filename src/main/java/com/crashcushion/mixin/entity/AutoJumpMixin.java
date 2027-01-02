package com.crashcushion.mixin.entity;

import com.crashcushion.guard.entity.MoveGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// With a movement speed of 1024 this looks at 100 million blocks each tick.
@Mixin(LocalPlayer.class)
public abstract class AutoJumpMixin {
	@ModifyExpressionValue(
		method = "updateAutoJump",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getSpeed()F")
	)
	private float crashcushion$lookAhead(float speed) {
		return MoveGuard.limitLookAhead(speed);
	}
}
