package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.FreezeGuard;
import com.crashcushion.guard.recover.RenderReset;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class RecoverPopupsMixin {
	@WrapOperation(
		method = "renderFrame",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;update(Lnet/minecraft/client/DeltaTracker;)V")
	)
	private void crashcushion$popups(Gui gui, DeltaTracker delta, Operation<Void> original) {
		FreezeGuard.game(RenderReset::popups, () -> original.call(gui, delta));
	}
}
