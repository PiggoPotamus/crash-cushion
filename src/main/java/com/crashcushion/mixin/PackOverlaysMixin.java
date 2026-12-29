package com.crashcushion.mixin;

import com.crashcushion.Config;
import com.crashcushion.guard.ZipIndex;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;
import net.minecraft.server.packs.FilePackResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FilePackResources.FileResourcesSupplier.class)
public abstract class PackOverlaysMixin {
	@ModifyExpressionValue(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/repository/Pack$Metadata;overlays()Ljava/util/List;"))
	private List<String> crashcushion$overlays(List<String> overlays) {
		return Config.vanillaCrashFixes ? ZipIndex.overlays(overlays) : overlays;
	}
}
