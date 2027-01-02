package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.Broken;
import com.crashcushion.guard.recover.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// The parts of a tick where it's known what to drop, see FreezeGuard
@Mixin(Minecraft.class)
public abstract class RecoverTickMixin {
	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;tick()V"))
	private void crashcushion$screen(Gui gui, Operation<Void> original) {
		FreezeGuard.game(Broken::screen, () -> original.call(gui));
	}

	@WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;tick()V"))
	private void crashcushion$particles(ParticleEngine engine, Operation<Void> original) {
		FreezeGuard.game(Broken::particles, () -> original.call(engine));
	}
}
