package com.crashcushion.mixin.resource;

import com.crashcushion.config.Config;
import com.crashcushion.guard.resource.ZipIndex;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;
import net.minecraft.server.packs.FilePackResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FilePackResources.FileResourcesSupplier.class)
public abstract class PackOverlaysMixin {
	@ModifyExpressionValue(
		method = "*",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/repository/Pack$Metadata;overlays()Ljava/util/List;")
	)
	private List<String> crashcushion$overlays(List<String> overlays) {
		return Config.packFixes ? ZipIndex.overlays(overlays) : overlays;
	}
}
