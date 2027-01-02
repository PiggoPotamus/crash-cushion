package com.crashcushion.mixin.render;

import com.crashcushion.guard.DrawPass;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Minecraft.class)
public abstract class DrawFrameMixin {
	// runTick also handles packets and jobs like building the search index.
	@WrapMethod(method = "renderFrame")
	private void crashcushion$drawFrame(boolean advance, Operation<Void> original) {
		boolean before = DrawPass.drawing();
		DrawPass.setDrawing(true);
		try {
			original.call(advance);
		} finally {
			DrawPass.setDrawing(before);
		}
	}
}
