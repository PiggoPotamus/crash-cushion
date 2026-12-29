package com.crashcushion.mixin;

import com.crashcushion.Config;
import com.crashcushion.guard.ItemGuard;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// see ItemGuard
@Mixin(ItemStackRenderState.class)
public abstract class ItemStackRenderStateMixin {
	@Shadow private int activeLayerCount;
	@Shadow private ItemStackRenderState.LayerRenderState[] layers;

	@Inject(method = "submit", at = @At("HEAD"), cancellable = true)
	private void crashcushion$limit(PoseStack pose, SubmitNodeCollector collector, int light, int overlay, int outline, CallbackInfo ci) {
		if (activeLayerCount > ItemGuard.MAX_LAYERS && Config.vanillaCrashFixes) {
			ci.cancel();
			return;
		}
		long sides = 0;
		for (int i = 0; i < activeLayerCount; i++) {
			if ((Object) layers[i] instanceof ItemGuard.Sides layer) sides += layer.crashcushion$sides();
		}
		if (outline != 0) sides *= 2; // the glow is all of it again
		if (!ItemGuard.draw(pose, (int) Math.min(sides, Integer.MAX_VALUE))) ci.cancel();
	}
}
