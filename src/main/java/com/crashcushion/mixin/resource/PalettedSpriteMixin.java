package com.crashcushion.mixin.resource;

import com.crashcushion.guard.resource.PackLimits;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.function.IntUnaryOperator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// An atlas can ask for any number of copies of one big picture. The game leaves out a copy that fails.
@Mixin(targets = "net.minecraft.client.renderer.texture.atlas.sources.PalettedPermutations$PalettedSpriteSupplier")
public abstract class PalettedSpriteMixin {
	@WrapOperation(
		method = "get",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/blaze3d/platform/NativeImage;mappedCopy(Ljava/util/function/IntUnaryOperator;)Lcom/mojang/blaze3d/platform/NativeImage;"
		)
	)
	private NativeImage crashcushion$count(NativeImage picture, IntUnaryOperator colors, Operation<NativeImage> original) {
		PackLimits.copy(picture.getWidth(), picture.getHeight());
		return original.call(picture, colors);
	}
}
