package com.crashcushion.mixin;

import com.crashcushion.Config;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// A walking speed of NaN makes the field of view NaN, and then the game looks for visible chunks forever.
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
	@ModifyReturnValue(method = "getFieldOfViewModifier", at = @At("RETURN"))
	private float crashcushion$fieldOfView(float modifier) {
		return Config.vanillaCrashFixes && !Float.isFinite(modifier) ? 1 : modifier;
	}
}
