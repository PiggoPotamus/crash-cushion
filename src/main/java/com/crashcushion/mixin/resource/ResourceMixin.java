package com.crashcushion.mixin.resource;

import com.crashcushion.guard.resource.PackLimits;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.io.InputStream;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// see PackLimits
@Mixin(Resource.class)
public abstract class ResourceMixin {
	@Shadow public abstract PackResources source();

	@ModifyReturnValue(method = "open", at = @At("RETURN"))
	private InputStream crashcushion$file(InputStream stream) {
		return PackLimits.file(PackLimits.notYours(source().location()), stream);
	}

	@ModifyExpressionValue(
		method = "openAsReader",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/Resource;open()Ljava/io/InputStream;")
	)
	private InputStream crashcushion$text(InputStream stream) {
		return PackLimits.text(stream);
	}
}
