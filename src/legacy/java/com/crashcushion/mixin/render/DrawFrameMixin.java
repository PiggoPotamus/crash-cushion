package com.crashcushion.mixin.render;

import com.crashcushion.guard.DrawPass;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class DrawFrameMixin {
	// runTick also handles packets and jobs like building the search index.
	@WrapOperation(
		method = "runTick",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V")
	)
	private void crashcushion$drawFrame(GameRenderer renderer, DeltaTracker delta, boolean advance, Operation<Void> original) {
		boolean before = DrawPass.drawing();
		DrawPass.setDrawing(true);
		try {
			original.call(renderer, delta, advance);
		} finally {
			DrawPass.setDrawing(before);
		}
	}
}
