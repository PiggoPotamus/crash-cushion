package com.crashcushion.mixin.resource;

import com.crashcushion.guard.resource.PackLimits;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Every frame gets its own texture on the graphics card, and a tiny picture can have a million of them.
// The game leaves out a picture that doesn't fit its frames.
@Mixin(SpriteResourceLoader.class)
public interface AnimationFramesMixin {
	@WrapOperation(
		method = "lambda$create$0",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/resources/metadata/animation/AnimationMetadataSection;calculateFrameSize(II)Lnet/minecraft/client/resources/metadata/animation/FrameSize;"
		)
	)
	private static FrameSize crashcushion$count(AnimationMetadataSection animation, int width, int height,
			Operation<FrameSize> original, @Local(argsOnly = true) Resource file) {
		FrameSize size = original.call(animation, width, height);
		return PackLimits.tooManyFrames(file.source().location(), animation, width, height, size)
			? new FrameSize(width + 1, height + 1) : size;
	}
}
