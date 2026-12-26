package com.crashcushion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.crashcushion.guard.TextGuard;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Name tags are laid out and drawn in full every frame, like titles.
@Mixin(EntityRenderer.class)
public abstract class EntityRendererNameTagMixin {
	@ModifyExpressionValue(method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V", at = {
		@At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;getNameTag(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/network/chat/Component;"),
		@At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;belowNameDisplay()Lnet/minecraft/network/chat/Component;")
	})
	private @Nullable Component crashcushion$clip(@Nullable Component name) {
		return TextGuard.clipNameTag(name);
	}
}
