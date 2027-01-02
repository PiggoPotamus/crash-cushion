package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.FreezeGuard;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// see FreezeGuard
@Mixin(GuiRenderState.class)
public abstract class RecoverGuiMixin {
	@Inject(method = {"addItem", "addText", "addGuiElement", "addGlyphToCurrentLayer"}, at = @At("HEAD"))
	private void crashcushion$check(CallbackInfo ci) {
		FreezeGuard.check();
	}
}
