package com.crashcushion.mixin.screen;

import com.crashcushion.guard.text.TextGuard;
import java.util.List;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(DebugScreenOverlay.class)
public abstract class DebugScreenOverlayMixin {
	@ModifyVariable(method = "extractLines", at = @At("HEAD"), argsOnly = true)
	private List<String> crashcushion$debugLines(List<String> lines) {
		return TextGuard.debugLines(lines);
	}
}
