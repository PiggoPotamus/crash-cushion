package com.crashcushion.mixin.resource;

import com.crashcushion.guard.resource.PackLimits;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(NativeImage.class)
public abstract class NativeImageMixin {
	@ModifyVariable(method = "read(Ljava/io/InputStream;)Lcom/mojang/blaze3d/platform/NativeImage;", at = @At("HEAD"), argsOnly = true)
	private static InputStream crashcushion$size(InputStream stream) throws IOException {
		return PackLimits.picture(stream);
	}
}
