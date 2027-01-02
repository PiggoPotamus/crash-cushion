package com.crashcushion.mixin.resource;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

// Reading the metadata can fail after the picture is made.
@Mixin(TextureContents.class)
public abstract class TextureContentsMixin {
	@ModifyExpressionValue(
		method = "load",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/blaze3d/platform/NativeImage;read(Ljava/io/InputStream;)Lcom/mojang/blaze3d/platform/NativeImage;"
		)
	)
	private static NativeImage crashcushion$keep(NativeImage image, @Share("image") LocalRef<NativeImage> made) {
		made.set(image);
		return image;
	}

	@WrapMethod(method = "load")
	private static TextureContents crashcushion$load(@Coerce ResourceProvider packs, Identifier id,
			Operation<TextureContents> original, @Share("image") LocalRef<NativeImage> made) {
		try {
			return original.call(packs, id);
		} catch (Throwable failure) {
			if (made.get() != null) made.get().close();
			throw failure;
		}
	}
}
