package com.crashcushion.mixin.item;

import com.crashcushion.CrashCushion;
import com.crashcushion.config.Config;
import com.crashcushion.guard.item.NestingGuard;
import com.google.common.util.concurrent.ExecutionError;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.HashedPatchMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// MC-306074: clicking an item in a container hashes all its components, and one that can't be encoded stops the click
// halfway. The item moves for you, but the server never hears of it. One that's nested too deeply crashes the game.
// A wrong hash is harmless: the server just sends the slot again.
@Mixin(HashedPatchMap.class)
public abstract class HashedPatchMapMixin {
	@WrapOperation(
		method = "lambda$create$0",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/network/HashedPatchMap$HashGenerator;apply(Ljava/lang/Object;)Ljava/lang/Object;"
		)
	)
	private static Object crashcushion$safeHash(HashedPatchMap.HashGenerator hasher, Object component, Operation<Object> original) {
		if (!Config.itemFixes || !CrashCushion.onClientThread()) return original.call(hasher, component);
		try {
			return original.call(hasher, component);
		} catch (RuntimeException e) {
			return 0;
		} catch (StackOverflowError | ExecutionError e) {
			if (!NestingGuard.outOfStack(e)) throw e;
			return 0;
		}
	}
}
