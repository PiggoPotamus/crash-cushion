package com.crashcushion.mixin.screen;

import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A long reason pushes the only button off the screen, and Esc does nothing here. The log has all of it.
@Mixin(DisconnectedScreen.class)
public abstract class DisconnectedScreenMixin extends Screen {
	@Shadow @Final private LinearLayout layout;

	private DisconnectedScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "repositionElements", at = @At("HEAD"))
	private void crashcushion$keepButton(CallbackInfo ci) {
		this.layout.visitWidgets(widget -> {
			if (!(widget instanceof MultiLineTextWidget reason)) return;
			int rest = this.layout.getHeight() - reason.getHeight();
			reason.setMaxRows(Math.max(1, (this.height - rest) / this.font.lineHeight));
		});
		this.layout.arrangeElements();
	}
}
