package com.crashcushion.mixin.screen;

import com.crashcushion.guard.text.TextGuard;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// The title of a container is drawn in full every frame.
@Mixin(MenuScreens.class)
public abstract class MenuScreensMixin {
	@ModifyVariable(method = "create", at = @At("HEAD"), argsOnly = true)
	private static Component crashcushion$clipTitle(Component title) {
		return TextGuard.clipTitle(title);
	}
}
