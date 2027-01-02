package com.crashcushion.displaytext.mixin;

import com.crashcushion.displaytext.DisplayText;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TextFeatureRenderer.class)
public abstract class TextFeatureRendererMixin extends RenderTypeFeatureRenderer<TextFeatureRenderer.Submit> {
	@WrapOperation(
		method = "buildGroup",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/feature/TextFeatureRenderer;renderText(Lnet/minecraft/client/gui/Font;Lnet/minecraft/client/renderer/feature/TextFeatureRenderer$GlyphRenderer;Lnet/minecraft/client/renderer/feature/TextFeatureRenderer$Content$Text;)V"
		)
	)
	private void displaytext$drawPrepared(Font font, TextFeatureRenderer.GlyphRenderer target,
			TextFeatureRenderer.Content.Text content, Operation<Void> original) {
		DisplayText.drawsPrepared = true;
		if (content.string() instanceof DisplayText text) {
			text.draw(font, target, content.color());
		} else {
			original.call(font, target, content);
		}
	}
}
