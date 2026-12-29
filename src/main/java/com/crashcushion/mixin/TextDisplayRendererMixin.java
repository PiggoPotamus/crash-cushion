package com.crashcushion.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.crashcushion.guard.TextDisplayGuard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.TextDisplayEntityRenderState;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// see TextDisplayGuard: caps new text laid out and letters drawn per frame, nearest displays first
@Mixin(targets = "net.minecraft.client.renderer.entity.DisplayRenderer$TextDisplayRenderer")
public abstract class TextDisplayRendererMixin {
	@Unique
	private static final String EXTRACT = "extractRenderState(Lnet/minecraft/world/entity/Display$TextDisplay;Lnet/minecraft/client/renderer/entity/state/TextDisplayEntityRenderState;F)V";

	@WrapOperation(method = EXTRACT, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Display$TextDisplay;cacheDisplay(Lnet/minecraft/world/entity/Display$TextDisplay$LineSplitter;)Lnet/minecraft/world/entity/Display$TextDisplay$CachedInfo;"))
	private Display.TextDisplay.CachedInfo crashcushion$layoutBudget(Display.TextDisplay entity, Display.TextDisplay.LineSplitter splitter, Operation<Display.TextDisplay.CachedInfo> original) {
		if (!TextDisplayGuard.on() || !(entity instanceof TextDisplayGuard.Cost cost) || cost.crashcushion$hasCache()) return original.call(entity, splitter);
		if (!TextDisplayGuard.mayLayOut()) {
			TextDisplayGuard.skipped();
			return null;
		}
		Display.TextDisplay.CachedInfo info = original.call(entity, splitter);
		TextDisplayGuard.laidOut(Math.max(cost.crashcushion$cost(info), info.lines().size() * 50)); // a line takes longer than a letter
		return info;
	}

	@Inject(method = EXTRACT, at = @At("TAIL"))
	private void crashcushion$drawBudget(Display.TextDisplay entity, TextDisplayEntityRenderState state, float partialTicks, CallbackInfo ci) {
		if (!TextDisplayGuard.on() || !(entity instanceof TextDisplayGuard.Cost cost)) return;
		// no text state = nothing is submitted for this display this frame
		boolean draw = state.cachedInfo != null && TextDisplayGuard.draw(
			Minecraft.getInstance().getEntityRenderDispatcher().distanceToSqr(entity),
			cost.crashcushion$cost(state.cachedInfo));
		if (!draw) state.textRenderState = null;
	}
}
