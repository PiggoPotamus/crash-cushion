package com.crashcushion.mixin.entity;

import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnderDragonRenderer.class)
public abstract class EnderDragonRendererMixin {
	// A dragon in a spawner can have any death time, and the light rays grow with its square.
	@ModifyExpressionValue(
		method = "extractRenderState(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;Lnet/minecraft/client/renderer/entity/state/EnderDragonRenderState;F)V",
		at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;dragonDeathTime:I")
	)
	private int crashcushion$clampDeathTime(int original) {
		return Config.dragonFix ? Math.clamp(original, 0, 200) : original;
	}
}
