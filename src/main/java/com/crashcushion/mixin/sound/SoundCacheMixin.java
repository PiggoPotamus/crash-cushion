package com.crashcushion.mixin.sound;

import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import net.minecraft.client.sounds.SoundBufferLibrary;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// The sound cache on the F3 screen crashes on a sound that couldn't be loaded.
@Mixin(SoundBufferLibrary.class)
public abstract class SoundCacheMixin {
	@WrapOperation(method = "enumerate", at = @At(value = "INVOKE", target = "Ljava/util/Map;forEach(Ljava/util/function/BiConsumer;)V"))
	private void crashcushion$onlyLoaded(Map<Object, CompletableFuture<?>> cache,
			BiConsumer<Object, CompletableFuture<?>> count, Operation<Void> original) {
		original.call(cache, !Config.packFixes ? count : (BiConsumer<Object, CompletableFuture<?>>) (id, sound) -> {
			if (sound.isDone() && !sound.isCompletedExceptionally()) count.accept(id, sound);
		});
	}
}
