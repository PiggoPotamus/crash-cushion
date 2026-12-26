package com.crashcushion.displaytext.mixin;

import net.minecraft.client.gui.font.FontSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.crashcushion.displaytext.FontVersion;

@Mixin(FontSet.class)
public class FontSetMixin {
	@Inject(method = "resetTextures", at = @At("HEAD"))
	private void displaytext$changed(CallbackInfo ci) {
		FontVersion.current++;
	}
}
