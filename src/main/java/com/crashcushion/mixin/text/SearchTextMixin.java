package com.crashcushion.mixin.text;

import com.crashcushion.config.Config;
import com.crashcushion.guard.text.TextGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.SessionSearchTrees;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// see TextGuard.searched
@Mixin(SessionSearchTrees.class)
public abstract class SearchTextMixin {
	@WrapOperation(
		method = "lambda$getTooltipLines$1",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/Component;getString()Ljava/lang/String;")
	)
	private static String crashcushion$read(Component line, Operation<String> original) {
		return Config.textGuard ? TextGuard.searched(line) : original.call(line);
	}
}
