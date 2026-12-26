package com.crashcushion.mixin;

import com.crashcushion.guard.CrowdGuard;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// see CrowdGuard
@Mixin(ClientLevel.class)
public abstract class CrowdTickMixin {
	@Inject(method = "tickEntities", at = @At("HEAD"))
	private void crashcushion$startTick(CallbackInfo ci) {
		CrowdGuard.startTick();
	}

	@Inject(method = "tickEntities", at = @At("RETURN"))
	private void crashcushion$endTick(CallbackInfo ci) {
		CrowdGuard.endTick();
	}
}
