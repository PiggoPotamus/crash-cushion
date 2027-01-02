package com.crashcushion.mixin.resource;

import com.crashcushion.guard.resource.PackLimits;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Textures can be parts of one picture. The size comes from the atlas, and only copying finds out that it doesn't fit.
@Mixin(targets = "net.minecraft.client.renderer.texture.atlas.sources.Unstitcher$RegionInstance")
public abstract class UnstitcherMixin {
	@WrapOperation(
		method = "get",
		at = @At(value = "NEW", target = "(Lcom/mojang/blaze3d/platform/NativeImage$Format;IIZ)Lcom/mojang/blaze3d/platform/NativeImage;")
	)
	private NativeImage crashcushion$count(NativeImage.Format format, int width, int height, boolean clear,
			Operation<NativeImage> original) {
		PackLimits.copy(width, height);
		return original.call(format, width, height, clear);
	}

	// vanilla never frees it
	@WrapOperation(
		method = "get",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/blaze3d/platform/NativeImage;copyRect(Lcom/mojang/blaze3d/platform/NativeImage;IIIIIIZZ)V"
		)
	)
	private void crashcushion$free(NativeImage picture, NativeImage part, int x, int y, int toX, int toY, int width,
			int height, boolean flipX, boolean flipY, Operation<Void> original) {
		try {
			original.call(picture, part, x, y, toX, toY, width, height, flipX, flipY);
		} catch (RuntimeException e) {
			part.close();
			throw e;
		}
	}
}
