package com.crashcushion.mixin;

import com.crashcushion.Config;
import com.crashcushion.guard.ZipIndex;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.Set;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.OverlayedPackResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({FilePackResources.class, OverlayedPackResources.class})
public abstract class PackNamespacesMixin {
	@ModifyReturnValue(method = "getNamespaces", at = @At("RETURN"))
	private Set<String> crashcushion$namespaces(Set<String> namespaces) {
		return Config.vanillaCrashFixes ? ZipIndex.namespaces(namespaces) : namespaces;
	}
}
