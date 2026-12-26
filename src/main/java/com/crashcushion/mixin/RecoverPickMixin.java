package com.crashcushion.mixin;

import com.crashcushion.guard.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// Finding the block you look at, or room for the third person camera, never ends if you look through
// something with a broken size. Go back to your own eyes.
@Mixin(Minecraft.class)
public abstract class RecoverPickMixin {
	@Shadow public LocalPlayer player;

	@WrapMethod(method = "pick")
	private void crashcushion$pick(float partialTicks, Operation<Void> original) {
		if (!FreezeGuard.left() && !FreezeGuard.visual(() -> original.call(partialTicks))) crashcushion$ownEyes();
	}

	@WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;update(Lnet/minecraft/client/DeltaTracker;)V"))
	private void crashcushion$camera(GameRenderer game, DeltaTracker delta, Operation<Void> original) {
		if (!FreezeGuard.left() && !FreezeGuard.visual(() -> original.call(game, delta))) crashcushion$ownEyes();
	}

	@Unique
	private void crashcushion$ownEyes() {
		if (player == null) return;
		Minecraft mc = (Minecraft) (Object) this;
		mc.setCameraEntity(player);
		Camera camera = mc.gameRenderer.mainCamera();
		camera.eyeHeight = camera.eyeHeightOld = player.getEyeHeight();
	}
}
