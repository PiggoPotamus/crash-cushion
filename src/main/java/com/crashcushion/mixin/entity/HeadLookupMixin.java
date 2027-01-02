package com.crashcushion.mixin.entity;

import com.crashcushion.CrashCushion;
import com.crashcushion.config.Config;
import com.crashcushion.guard.entity.SkinThreads;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.authlib.GameProfile;
import java.util.concurrent.CompletableFuture;
import net.minecraft.TracingExecutor;
import net.minecraft.server.players.ProfileResolver;
import net.minecraft.world.item.component.ResolvableProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// see SkinThreads
@Mixin(ResolvableProfile.Dynamic.class)
public abstract class HeadLookupMixin {
	@WrapMethod(method = "resolveProfile")
	private CompletableFuture<GameProfile> crashcushion$enough(ProfileResolver resolver,
			Operation<CompletableFuture<GameProfile>> original) {
		if (Config.vanillaCrashFixes && CrashCushion.onClientThread() && SkinThreads.tooManyLookups()) {
			return CompletableFuture.completedFuture(((ResolvableProfile) (Object) this).partialProfile()); // a default skin
		}
		return original.call(resolver);
	}

	@WrapOperation(
		method = "resolveProfile",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Util;nonCriticalIoPool()Lnet/minecraft/TracingExecutor;")
	)
	private TracingExecutor crashcushion$fewThreads(Operation<TracingExecutor> original) {
		return Config.vanillaCrashFixes && CrashCushion.onClientThread() ? SkinThreads.lookups() : original.call();
	}
}
