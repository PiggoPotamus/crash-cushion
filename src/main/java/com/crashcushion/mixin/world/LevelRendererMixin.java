package com.crashcushion.mixin.world;

import com.crashcushion.guard.DrawPass;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// see DrawPass
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void crashcushion$startWorld(CallbackInfo ci) {
		DrawPass.setWorld(true);
		DrawPass.setMain(false); // the shadows can come first
	}

	@Inject(method = "render", at = @At("RETURN"))
	private void crashcushion$endWorld(CallbackInfo ci) {
		DrawPass.setWorld(false);
	}

	@Inject(method = "submitEntities", at = @At("HEAD"))
	private void crashcushion$startMain(CallbackInfo ci) {
		DrawPass.setMain(true);
	}

	@Inject(method = "submitBlockEntities", at = @At("RETURN"))
	private void crashcushion$endMain(CallbackInfo ci) {
		DrawPass.setMain(false);
	}
}
