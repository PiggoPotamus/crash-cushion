package com.crashcushion.mixin.entity;

import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.entity.layers.StuckInBodyLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// arrows and bee stingers stuck in a player: the server sends how many, and each is a whole model
@Mixin(StuckInBodyLayer.class)
public abstract class StuckInBodyLayerMixin {
	@Unique
	private static final int MAX_STUCK_ARROWS = 256;

	@ModifyExpressionValue(
		method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/entity/layers/StuckInBodyLayer;numStuck(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)I"
		)
	)
	private int crashcushion$cap(int count) {
		return Config.entityGuard ? Math.min(count, MAX_STUCK_ARROWS) : count;
	}
}
