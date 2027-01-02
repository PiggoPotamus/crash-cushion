package com.crashcushion.mixin.block;

import com.crashcushion.config.Config;
import com.crashcushion.guard.block.BlockEntityDrawing;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.client.renderer.blockentity.state.SignRenderState;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.block.entity.SignText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A sign only shows the first line of a text, so the rest doesn't have to be split into lines.
@Mixin(AbstractSignRenderer.class)
public abstract class AbstractSignRendererMixin {
	@Inject(method = "submitSignText", at = @At("HEAD"), cancellable = true)
	private void crashcushion$textBudget(SignRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
			boolean front, CallbackInfo ci) {
		SignText text = front ? state.frontText : state.backText;
		if (!BlockEntityDrawing.drawSignText(text, state.blockPos, state.drawOutline)) ci.cancel();
	}

	@WrapOperation(
		method = "method_65819",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/Font;split(Lnet/minecraft/network/chat/FormattedText;I)Ljava/util/List;"
		)
	)
	private List<FormattedCharSequence> crashcushion$firstLineOnly(Font font, FormattedText text, int width,
			Operation<List<FormattedCharSequence>> original) {
		if (!Config.textGuard) return original.call(font, text, width);
		return original.call(font, font.substrByWidth(text, width * 2), width);
	}
}
