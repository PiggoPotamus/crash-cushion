package com.crashcushion.mixin;

import com.crashcushion.guard.TextGuard;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// container titles are drawn in full every frame too
@Mixin(MenuScreens.class)
public abstract class MenuScreensMixin {
	@ModifyVariable(method = "create", at = @At("HEAD"), argsOnly = true)
	private static Component crashcushion$clipTitle(Component title) {
		return TextGuard.clipTitle(title);
	}
}
