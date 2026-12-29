package com.crashcushion.mixin;

import com.crashcushion.Config;
import com.crashcushion.guard.ZipIndex;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// see ZipIndex
@Mixin(FilePackResources.class)
public abstract class FilePackResourcesMixin {
	@Shadow protected abstract String addPrefix(String path);

	@WrapOperation(method = "listResources", at = @At(value = "INVOKE", target = "Ljava/util/zip/ZipFile;entries()Ljava/util/Enumeration;"))
	private Enumeration<? extends ZipEntry> crashcushion$folder(ZipFile zip, Operation<Enumeration<? extends ZipEntry>> original, PackType type, String namespace, String directory, PackResources.ResourceOutput output) {
		if (!Config.vanillaCrashFixes) return original.call(zip);
		return ZipIndex.startingWith(zip, addPrefix(type.getDirectory() + "/" + namespace + "/") + directory + "/");
	}

	@WrapOperation(method = "getNamespaces", at = @At(value = "INVOKE", target = "Ljava/util/zip/ZipFile;entries()Ljava/util/Enumeration;"))
	private Enumeration<? extends ZipEntry> crashcushion$type(ZipFile zip, Operation<Enumeration<? extends ZipEntry>> original, PackType type) {
		return Config.vanillaCrashFixes ? ZipIndex.startingWith(zip, addPrefix(type.getDirectory() + "/")) : original.call(zip);
	}
}
