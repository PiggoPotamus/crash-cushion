package com.crashcushion.mixin.sound;

import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.audio.Channel;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
	// A channel that never started won't stop by itself.
	@WrapMethod(method = {"lambda$play$2", "lambda$play$4"})
	private static void crashcushion$start(@Coerce Object sound, Channel channel, Operation<Void> original) {
		try {
			original.call(sound, channel);
		} catch (Throwable failure) {
			channel.destroy();
			throw failure;
		}
	}

	// Same for one whose file can't be read.
	@WrapOperation(
		method = "play",
		at = @At(
			value = "INVOKE",
			target = "Ljava/util/concurrent/CompletableFuture;thenAccept(Ljava/util/function/Consumer;)Ljava/util/concurrent/CompletableFuture;"
		)
	)
	private CompletableFuture<Void> crashcushion$broken(CompletableFuture<Object> file, Consumer<Object> start,
			Operation<CompletableFuture<Void>> original, @Local ChannelAccess.ChannelHandle handle) {
		file.whenComplete((sound, error) -> {
			if (error != null) handle.execute(Channel::destroy);
		});
		return original.call(file, start);
	}

	// Every sound name that doesn't exist is written to the log once, and remembered for that until the next reload.
	// They can be 32000 letters long, and a server can make up a new one each time.
	@WrapOperation(method = "play", at = @At(value = "INVOKE", target = "Ljava/util/Set;add(Ljava/lang/Object;)Z"))
	private boolean crashcushion$limitWarnings(Set<Object> warned, Object name, Operation<Boolean> original) {
		return (!Config.soundSpamFix || warned.size() < 1000) && original.call(warned, name);
	}
}
