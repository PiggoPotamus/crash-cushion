package com.crashcushion.mixin;

import com.crashcushion.RenderReset;
import com.crashcushion.guard.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// The rest of the frame has to run even if drawing failed, or the window never gets another one.
// It then shows the last picture again.
@Mixin(Minecraft.class)
public abstract class RecoverFrameMixin {
	@Unique private boolean crashcushion$skipDrawing;

	@WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;update()V"))
	private void crashcushion$popups(Gui gui, Operation<Void> original) {
		FreezeGuard.game(RenderReset::popups, () -> original.call(gui));
	}

	@WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;update()V"))
	private void crashcushion$light(ClientLevel level, Operation<Void> original) {
		FreezeGuard.game(() -> original.call(level));
	}

	@WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;extract(Lnet/minecraft/client/DeltaTracker;Z)V"))
	private void crashcushion$extract(GameRenderer game, DeltaTracker delta, boolean advanceGameTime, Operation<Void> original) {
		crashcushion$skipDrawing = FreezeGuard.left();
		if (crashcushion$skipDrawing) return;
		crashcushion$skipDrawing = !FreezeGuard.visual(() -> original.call(game, delta, advanceGameTime));
		if (!crashcushion$skipDrawing) return;
		// players in a menu can be drawn here already
		Minecraft mc = (Minecraft) (Object) this;
		RenderReset.afterDrawing(game, mc.levelRenderer);
		RenderReset.scheduleReload(mc);
	}

	@WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render()V"))
	private void crashcushion$render(GameRenderer game, Operation<Void> original) {
		if (crashcushion$skipDrawing) return;
		// Without the last pass the reset can't close it, and nothing could be drawn after that.
		if (RenderReset.lastPass == null) {
			original.call(game);
			return;
		}
		if (FreezeGuard.visual(() -> original.call(game))) return;
		Minecraft mc = (Minecraft) (Object) this;
		RenderReset.afterDrawing(game, mc.levelRenderer);
		RenderReset.scheduleReload(mc);
	}
}
