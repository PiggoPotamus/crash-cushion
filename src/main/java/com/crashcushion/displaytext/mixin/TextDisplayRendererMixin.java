package com.crashcushion.displaytext.mixin;

import com.crashcushion.config.Config;
import com.crashcushion.displaytext.DisplayText;
import com.crashcushion.displaytext.TextCache;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.client.renderer.entity.state.TextDisplayEntityRenderState;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DisplayRenderer.TextDisplayRenderer.class)
public class TextDisplayRendererMixin {
	@Inject(
		method = "extractRenderState(Lnet/minecraft/world/entity/Display$TextDisplay;Lnet/minecraft/client/renderer/entity/state/TextDisplayEntityRenderState;F)V",
		at = @At("TAIL")
	)
	private void displaytext$passCache(Display.TextDisplay entity, TextDisplayEntityRenderState state,
			float partialTicks, CallbackInfo ci) {
		if ((Object) state instanceof TextCache.Holder to && (Object) entity instanceof TextCache.Holder from) {
			to.displaytext$cache(from.displaytext$cache());
		}
	}

	/** The second use of lines() is the loop that submits them one by one. */
	@WrapOperation(
		method = "submitInner(Lnet/minecraft/client/renderer/entity/state/TextDisplayEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IF)V",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Display$TextDisplay$CachedInfo;lines()Ljava/util/List;",
			ordinal = 1
		)
	)
	private List<Display.TextDisplay.CachedLine> displaytext$submitOnce(Display.TextDisplay.CachedInfo info,
		Operation<List<Display.TextDisplay.CachedLine>> original,
			@Local(argsOnly = true) TextDisplayEntityRenderState state, @Local(argsOnly = true) PoseStack poseStack,
			@Local(argsOnly = true) SubmitNodeCollector collector, @Local(argsOnly = true) int light,
				@Local(argsOnly = true) float progress) {
		List<Display.TextDisplay.CachedLine> lines = original.call(info);
		TextCache cache = (Object) state instanceof TextCache.Holder holder ? holder.displaytext$cache() : null;
		if (!Config.optimiseTextDisplays || lines.isEmpty() || cache == null || !DisplayText.canDraw()) {
			return lines;
		}

		Display.TextDisplay.TextRenderState text = state.textRenderState;
		byte flags = text.flags();
		boolean shadow = (flags & Display.TextDisplay.FLAG_SHADOW) != 0;
		boolean seeThrough = (flags & Display.TextDisplay.FLAG_SEE_THROUGH) != 0;
		int color = text.textOpacity().get(progress) << 24 | 0xFFFFFF;
		DisplayText all = new DisplayText(cache, info, Display.TextDisplay.getAlign(flags), shadow);
		Font.DisplayMode mode = seeThrough ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.POLYGON_OFFSET;
		collector.submitText(poseStack, 0, 0, all, shadow, mode, light, color, 0, 0);
		return List.of();
	}
}
