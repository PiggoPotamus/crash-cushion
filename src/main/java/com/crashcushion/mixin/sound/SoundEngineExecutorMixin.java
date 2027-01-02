package com.crashcushion.mixin.sound;

import com.crashcushion.CrashCushion;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.BooleanSupplier;
import net.minecraft.client.sounds.SoundEngineExecutor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Out of memory on this thread closes the game, or the next sound waits for it forever.
@Mixin(SoundEngineExecutor.class)
public abstract class SoundEngineExecutorMixin {
	@WrapOperation(
		method = "run",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/sounds/SoundEngineExecutor;managedBlock(Ljava/util/function/BooleanSupplier;)V"
		)
	)
	private void crashcushion$keepRunning(SoundEngineExecutor executor, BooleanSupplier stop, Operation<Void> original) {
		try {
			original.call(executor, stop);
		} catch (Throwable e) {
			try {
				CrashCushion.LOGGER.error("A sound crashed", e);
			} catch (Throwable ignored) {
				// even logging can run out of memory
			}
		}
	}
}
