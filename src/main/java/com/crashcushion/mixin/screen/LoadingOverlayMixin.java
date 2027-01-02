package com.crashcushion.mixin.screen;

import com.crashcushion.guard.network.HoldToLeave;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void crashcushion$holdToLeave(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		HoldToLeave.drawWhileLoading(graphics);
	}
}
