package com.crashcushion.mixin.resource;

import net.minecraft.client.resources.server.DownloadedPackSource;
import net.minecraft.client.resources.server.PackReloadConfig;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(DownloadedPackSource.class)
public interface DownloadedPackSourceAccessor {
	@Accessor("pendingReload")
	PackReloadConfig.@Nullable Callbacks crashcushion$pending();
}
