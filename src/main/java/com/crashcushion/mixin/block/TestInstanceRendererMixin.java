package com.crashcushion.mixin.block;

import com.crashcushion.config.Config;
import com.crashcushion.guard.block.BlockEntityDrawing;
import com.crashcushion.guard.text.TextGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.blockentity.TestInstanceRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import net.minecraft.world.level.block.entity.TestInstanceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Test instance blocks draw a floating label for every error marker, every frame, with no cap.
@Mixin(TestInstanceRenderer.class)
public abstract class TestInstanceRendererMixin {
	@Unique private static final int MAX_LABEL = 128;

	@Inject(method = "submitErrorMarker", at = @At("HEAD"), cancellable = true)
	private void crashcushion$budget(TestInstanceBlockEntity.ErrorMarker error, CallbackInfo ci) {
		if (!BlockEntityDrawing.drawErrorMarker()) ci.cancel();
	}

	// labels are plain strings, so § codes (like §k) would still apply: strip them and keep it short
	@WrapOperation(
		method = "submitErrorMarker",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/Component;getString()Ljava/lang/String;")
	)
	private String crashcushion$cleanText(Component text, Operation<String> original) {
		String s = original.call(text);
		if (!Config.blockEntityGuard) return s;
		s = StringUtil.stripColor(TextGuard.head(s, MAX_LABEL * 4)); // color codes are slow to find
		return s.length() > MAX_LABEL ? TextGuard.head(s, MAX_LABEL) + "..." : s;
	}
}
