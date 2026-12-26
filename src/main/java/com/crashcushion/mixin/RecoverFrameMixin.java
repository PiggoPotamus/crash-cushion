package com.crashcushion.mixin;

import com.crashcushion.RenderReset;
import com.crashcushion.guard.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// The rest of the frame has to run even if drawing failed, or the window never gets another one.
// It then shows the last picture again.
@Mixin(Minecraft.class)
public abstract class RecoverFrameMixin {
	@Unique private boolean crashcushion$skipDrawing;

	@WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;extract(Lnet/minecraft/client/DeltaTracker;Z)V"))
	private void crashcushion$extract(GameRenderer game, DeltaTracker delta, boolean advanceGameTime, Operation<Void> original) {
		crashcushion$skipDrawing = FreezeGuard.left();
		if (crashcushion$skipDrawing) return;
		crashcushion$skipDrawing = !FreezeGuard.visual(() -> original.call(game, delta, advanceGameTime));
		if (crashcushion$skipDrawing) RenderReset.scheduleReload((Minecraft) (Object) this);
	}

	@WrapOperation(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render()V"))
	private void crashcushion$render(GameRenderer game, Operation<Void> original) {
		if (crashcushion$skipDrawing) return;
		if (FreezeGuard.visual(() -> original.call(game))) return;
		Minecraft mc = (Minecraft) (Object) this;
		RenderReset.afterDrawing(game, mc.levelRenderer);
		RenderReset.scheduleReload(mc);
	}
}
