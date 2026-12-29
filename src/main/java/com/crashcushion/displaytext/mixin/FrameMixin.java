package com.crashcushion.displaytext.mixin;

import com.crashcushion.displaytext.KeptMeshes;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class FrameMixin {
	@Inject(method = "runTick", at = @At("HEAD"))
	private void displaytext$frame(CallbackInfo ci) {
		KeptMeshes.newFrame();
	}
}
