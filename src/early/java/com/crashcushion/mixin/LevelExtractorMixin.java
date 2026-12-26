package com.crashcushion.mixin;

import com.crashcushion.guard.BannerGuard;
import com.crashcushion.guard.BlockEntityGuard;
import com.crashcushion.guard.EntityGuard;
import com.crashcushion.guard.ShadowGuard;
import com.crashcushion.guard.TextDisplayGuard;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// the main view gets the full block entity budget even if a shader's shadow pass already used some
@Mixin(LevelRenderer.class)
public abstract class LevelExtractorMixin {
	@Inject(method = "extractLevel", at = @At("HEAD"))
	private void crashcushion$resetBudget(CallbackInfo ci) {
		BlockEntityGuard.newPass();
		BannerGuard.newPass();
		EntityGuard.newPass();
		TextDisplayGuard.newPass();
		ShadowGuard.newPass();
	}
}
