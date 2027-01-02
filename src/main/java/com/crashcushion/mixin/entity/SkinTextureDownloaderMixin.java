package com.crashcushion.mixin.entity;

import com.crashcushion.config.Config;
import com.crashcushion.guard.entity.SkinThreads;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.TracingExecutor;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// see SkinThreads
@Mixin(SkinTextureDownloader.class)
public abstract class SkinTextureDownloaderMixin {
	@WrapOperation(
		method = "downloadAndRegisterSkin",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Util;nonCriticalIoPool()Lnet/minecraft/TracingExecutor;")
	)
	private TracingExecutor crashcushion$fewThreads(Operation<TracingExecutor> original) {
		return Config.vanillaCrashFixes ? SkinThreads.downloads() : original.call();
	}
}
