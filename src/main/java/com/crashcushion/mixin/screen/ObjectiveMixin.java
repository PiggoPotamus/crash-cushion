package com.crashcushion.mixin.screen;

import com.crashcushion.guard.text.TextGuard;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Objective.class)
public abstract class ObjectiveMixin {
	@ModifyReturnValue(method = "getDisplayName", at = @At("RETURN"))
	private Component crashcushion$clip(Component text) {
		return TextGuard.clipScoreboard(text);
	}
}
