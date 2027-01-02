package com.crashcushion.mixin.entity;

import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;

// A walking speed of NaN makes the field of view NaN, and then the game looks for visible chunks forever.
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
	@WrapMethod(method = "getFieldOfViewModifier") // all of it, other mods calculate it again at the end
	private float crashcushion$fieldOfView(boolean firstPerson, float effectScale, Operation<Float> original) {
		float modifier = original.call(firstPerson, effectScale);
		return Config.vanillaCrashFixes && !Float.isFinite(modifier) ? 1 : modifier;
	}
}
