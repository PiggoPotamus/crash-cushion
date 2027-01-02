package com.crashcushion.mixin.entity;

import com.crashcushion.guard.text.NameTagGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// see NameTagGuard.secretName
@Mixin(LivingEntityRenderer.class)
public abstract class UpsideDownNameMixin {
	@ModifyExpressionValue(
		method = "isEntityUpsideDown",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;getCustomName()Lnet/minecraft/network/chat/Component;"
		)
	)
	private @Nullable Component crashcushion$skipHuge(@Nullable Component name) {
		return NameTagGuard.secretName(name);
	}
}
