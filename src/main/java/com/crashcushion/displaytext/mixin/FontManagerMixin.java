package com.crashcushion.displaytext.mixin;

import com.crashcushion.displaytext.FontVersion;
import net.minecraft.client.gui.font.FontManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FontManager.class)
public class FontManagerMixin {
	/** also covers sprites from atlases, which have no FontSet */
	@Inject(method = {"apply", "updateOptions"}, at = @At("TAIL"))
	private void displaytext$changed(CallbackInfo ci) {
		FontVersion.current++;
	}
}
