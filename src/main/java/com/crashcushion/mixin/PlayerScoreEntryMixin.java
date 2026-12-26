package com.crashcushion.mixin;

import com.crashcushion.guard.TextGuard;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.PlayerScoreEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerScoreEntry.class)
public abstract class PlayerScoreEntryMixin {
	@ModifyReturnValue(method = "ownerName", at = @At("RETURN"))
	private Component crashcushion$clip(Component text) {
		return TextGuard.clipScoreboard(text);
	}
}
