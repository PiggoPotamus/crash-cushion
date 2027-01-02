package com.crashcushion.mixin.resource;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.CubemapTextureProvider;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// Another face can fail after the big picture is made.
@Mixin(CubemapTextureProvider.class)
public abstract class PanoramaMixin {
	@Unique private static final String LOAD = "prepareState(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/texture/TextureContents;";

	@ModifyExpressionValue(method = LOAD, at = @At(value = "NEW", target = "com/mojang/blaze3d/platform/NativeImage"))
	private NativeImage crashcushion$keep(NativeImage image, @Share("image") LocalRef<NativeImage> made) {
		made.set(image);
		return image;
	}

	@WrapMethod(method = LOAD)
	private TextureContents crashcushion$panorama(ResourceManager faces, Identifier id, Operation<TextureContents> original,
			@Share("image") LocalRef<NativeImage> made) {
		try {
			return original.call(faces, id);
		} catch (Throwable failure) {
			if (made.get() != null) made.get().close();
			throw failure;
		}
	}
}
