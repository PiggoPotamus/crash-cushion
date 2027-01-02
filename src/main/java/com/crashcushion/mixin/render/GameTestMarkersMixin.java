package com.crashcushion.mixin.render;

import com.crashcushion.guard.block.BlockEntityDrawing;
import java.util.Map;
import net.minecraft.client.renderer.debug.GameTestBlockHighlightRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A box with text that stays for 10 seconds. Any server can send them, not only test ones.
@Mixin(GameTestBlockHighlightRenderer.class)
public abstract class GameTestMarkersMixin {
	@Shadow @Final private Map<?, ?> markers;

	@Inject(method = "highlightPos", at = @At("HEAD"), cancellable = true)
	private void crashcushion$limitMarkers(CallbackInfo ci) {
		if (BlockEntityDrawing.tooManyMarkers(markers.size())) ci.cancel();
	}
}
