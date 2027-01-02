package com.crashcushion.mixin.block;

import com.crashcushion.guard.block.BannerGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BannerRenderer.class)
public abstract class BannerRendererMixin {
	@ModifyExpressionValue(
		method = "extractRenderState(Lnet/minecraft/world/level/block/entity/BannerBlockEntity;Lnet/minecraft/client/renderer/blockentity/state/BannerRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/block/entity/BannerBlockEntity;getPatterns()Lnet/minecraft/world/level/block/entity/BannerPatternLayers;"
		)
	)
	private BannerPatternLayers crashcushion$limitLayers(BannerPatternLayers layers) {
		return BannerGuard.forBlock(layers);
	}
}
