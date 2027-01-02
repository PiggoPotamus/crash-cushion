package com.crashcushion.mixin.entity;

import com.crashcushion.guard.text.TextDisplayGuard;
import com.crashcushion.guard.text.TextGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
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

	@WrapOperation(
		method = EXTRACT,
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Display$TextDisplay;cacheDisplay(Lnet/minecraft/world/entity/Display$TextDisplay$LineSplitter;)Lnet/minecraft/world/entity/Display$TextDisplay$CachedInfo;"
		)
	)
	private Display.TextDisplay.CachedInfo crashcushion$layoutBudget(Display.TextDisplay entity,
			Display.TextDisplay.LineSplitter splitter, Operation<Display.TextDisplay.CachedInfo> original) {
		if (!(entity instanceof TextDisplayGuard.Cost cost)) return crashcushion$read(entity, splitter, original);
		cost.crashcushion$checkSettings();
		if (!TextDisplayGuard.on() || cost.crashcushion$hasCache()) return crashcushion$read(entity, splitter, original);
		if (!TextDisplayGuard.mayLayOut()) return null;
		Display.TextDisplay.CachedInfo info = crashcushion$read(entity, splitter, original);
		int letters = Math.max(cost.crashcushion$cost(info), info.lines().size() * 50); // a line takes longer than a letter
		TextDisplayGuard.laidOut(Math.max(letters, cost.crashcushion$parts())); // and empty parts take time too
		return info;
	}

	// it has its own limit for one text
	@Unique
	private static Display.TextDisplay.CachedInfo crashcushion$read(Display.TextDisplay entity,
			Display.TextDisplay.LineSplitter splitter, Operation<Display.TextDisplay.CachedInfo> original) {
		return TextGuard.reading(TextGuard.Source.TEXT_DISPLAY, () -> original.call(entity, splitter));
	}

	@Inject(method = EXTRACT, at = @At("TAIL"))
	private void crashcushion$drawBudget(Display.TextDisplay entity, TextDisplayEntityRenderState state,
			float partialTicks, CallbackInfo ci) {
		if (!TextDisplayGuard.on() || !(entity instanceof TextDisplayGuard.Cost cost)) return;
		// no text state = nothing is submitted for this display this frame
		boolean draw = state.cachedInfo != null && TextDisplayGuard.draw(
			Minecraft.getInstance().getEntityRenderDispatcher().distanceToSqr(entity),
			cost.crashcushion$cost(state.cachedInfo));
		if (!draw) state.textRenderState = null;
	}
}
