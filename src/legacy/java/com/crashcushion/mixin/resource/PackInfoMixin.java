package com.crashcushion.mixin.resource;

import com.crashcushion.guard.resource.PackLimits;
import java.io.InputStream;
import net.minecraft.server.packs.AbstractPackResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// Packs read their own pack.mcmeta here, all other .mcmeta files go through ResourceMetadataMixin.
@Mixin(AbstractPackResources.class)
public abstract class PackInfoMixin {
	@ModifyVariable(method = "getMetadataFromStream", at = @At("HEAD"), argsOnly = true)
	private static InputStream crashcushion$limit(InputStream stream) {
		return PackLimits.info(stream);
	}
}
