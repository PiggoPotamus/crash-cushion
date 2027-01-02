package com.crashcushion.mixin.resource;

import com.crashcushion.guard.resource.PackLimits;
import java.io.InputStream;
import net.minecraft.server.packs.resources.ResourceMetadata;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// A few KB in a zip can be gigabytes of .mcmeta.
@Mixin(ResourceMetadata.class)
public interface ResourceMetadataMixin {
	@ModifyVariable(method = "fromJsonStream", at = @At("HEAD"), argsOnly = true)
	private static InputStream crashcushion$limit(InputStream stream) {
		return PackLimits.info(stream);
	}
}
