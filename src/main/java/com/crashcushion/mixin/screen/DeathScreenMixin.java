package com.crashcushion.mixin.screen;

import com.crashcushion.guard.text.TextGuard;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// The death message is drawn in full every frame.
@Mixin(DeathScreen.class)
public abstract class DeathScreenMixin {
	@ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
	private static @Nullable Component crashcushion$clipMessage(@Nullable Component message) {
		return TextGuard.clipTitle(message);
	}
}
