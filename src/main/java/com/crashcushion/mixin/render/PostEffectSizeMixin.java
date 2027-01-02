package com.crashcushion.mixin.render;

import com.crashcushion.guard.screen.ScreenEffects;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.PostChainConfig;
import net.minecraft.client.renderer.ShaderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// A screen effect that's too big crashes or freezes the game. It's left out like one with a mistake in it.
@Mixin(ShaderManager.class)
public abstract class PostEffectSizeMixin {
	@ModifyExpressionValue(
		method = "loadPostChain",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/serialization/DataResult;getOrThrow(Ljava/util/function/Function;)Ljava/lang/Object;"
		)
	)
	private static Object crashcushion$check(Object effect) {
		ScreenEffects.effect((PostChainConfig) effect);
		return effect;
	}
}
