package com.crashcushion.mixin.entity;

import com.crashcushion.guard.text.NameTagGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// see NameTagGuard.secretName
@Mixin(MobRenderer.class)
public abstract class SecretNameMixin {
	@ModifyExpressionValue(
		method = "checkMagicName",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getCustomName()Lnet/minecraft/network/chat/Component;")
	)
	private static @Nullable Component crashcushion$skipHuge(@Nullable Component name) {
		return NameTagGuard.secretName(name);
	}
}
