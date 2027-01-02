package com.crashcushion.mixin.sound;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.audio.Channel;
import com.mojang.blaze3d.audio.Library;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.sounds.ChannelAccess;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ChannelAccess.class)
public abstract class ChannelAccessMixin {
	@Shadow @Final private Library library;
	@Unique private @Nullable Channel crashcushion$pending; // only on the sound thread

	@ModifyExpressionValue(
		method = "lambda$createHandle$0",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/blaze3d/audio/Library;acquireChannel(Lcom/mojang/blaze3d/audio/Library$Pool;)Lcom/mojang/blaze3d/audio/Channel;"
		)
	)
	private @Nullable Channel crashcushion$remember(@Nullable Channel channel) {
		crashcushion$pending = channel;
		return channel;
	}

	// Wrap the whole task before it's queued. The game waits even if making the handle failed.
	@ModifyArg(
		method = "createHandle",
		at = @At(value = "INVOKE", target = "Ljava/util/concurrent/Executor;execute(Ljava/lang/Runnable;)V")
	)
	private Runnable crashcushion$answer(Runnable task, @Local CompletableFuture<?> result) {
		return () -> {
			try {
				task.run();
			} finally {
				Channel channel = crashcushion$pending;
				crashcushion$pending = null;
				if (!result.isDone()) {
					result.complete(null);
					if (channel != null) library.releaseChannel(channel);
				}
			}
		};
	}
}
