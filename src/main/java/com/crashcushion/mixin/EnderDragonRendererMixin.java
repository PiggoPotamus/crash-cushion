package com.crashcushion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.crashcushion.Config;
import com.crashcushion.guard.DragonGuard;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnderDragonRenderer.class)
public abstract class EnderDragonRendererMixin {
	// never draw more than the normal end-of-death amount of rays
	@ModifyExpressionValue(method = "extractRenderState(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;Lnet/minecraft/client/renderer/entity/state/EnderDragonRenderState;F)V",
		at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;dragonDeathTime:I"))
	private int crashcushion$clampDeathTime(int original) {
		return Config.dragonFix ? DragonGuard.renderTime(original) : original;
	}
}
