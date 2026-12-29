package com.crashcushion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.crashcushion.guard.TextGuard;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Name tags are laid out and drawn in full every frame, like titles.
@Mixin(EntityRenderer.class)
public abstract class EntityRendererNameTagMixin {
	@WrapOperation(method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;getNameTag(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/network/chat/Component;"))
	private @Nullable Component crashcushion$tooManyParts(EntityRenderer<?, ?> renderer, Entity entity, Operation<Component> original) {
		// frames show the name of their item
		Component warning = TextGuard.tooManyParts(entity instanceof ItemFrame frame ? frame.getItem().getCustomName() : entity.getCustomName());
		return warning == null ? original.call(renderer, entity) : warning;
	}

	@ModifyExpressionValue(method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V", at = {
		@At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;getNameTag(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/network/chat/Component;"),
		@At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;belowNameDisplay()Lnet/minecraft/network/chat/Component;")
	})
	private @Nullable Component crashcushion$limit(@Nullable Component name, @Local(argsOnly = true) Entity entity) {
		return TextGuard.nameTag(name, entity);
	}
}
