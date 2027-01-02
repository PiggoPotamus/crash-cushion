package com.crashcushion.mixin.screen;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.guard.screen.CachedList;
import com.crashcushion.guard.text.TextGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
	// Keep the short version, but wait until the player opens the list to say so.
	@Unique private @Nullable Component crashcushion$cutHeader;
	@Unique private @Nullable Component crashcushion$cutFooter;

	// Sorting every listed player each frame to show 80 is slow, see CachedList.
	@WrapMethod(method = "getPlayerInfos")
	private List<PlayerInfo> crashcushion$cacheTabList(Operation<List<PlayerInfo>> original) {
		return CachedList.TAB_LIST.get(null, original::call);
	}

	@Inject(method = "reset", at = @At("HEAD"))
	private void crashcushion$reset(CallbackInfo ci) {
		crashcushion$cutHeader = crashcushion$cutFooter = null;
	}

	@ModifyVariable(method = "setHeader", at = @At("HEAD"), argsOnly = true)
	private @Nullable Component crashcushion$clipHeader(@Nullable Component text) {
		Component clipped = TextGuard.clipTabHeader(text);
		crashcushion$cutHeader = clipped == text ? null : clipped;
		return clipped;
	}

	@ModifyVariable(method = "setFooter", at = @At("HEAD"), argsOnly = true)
	private @Nullable Component crashcushion$clipFooter(@Nullable Component text) {
		Component clipped = TextGuard.clipTabHeader(text);
		crashcushion$cutFooter = clipped == text ? null : clipped;
		return clipped;
	}

	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;split(Lnet/minecraft/network/chat/FormattedText;I)Ljava/util/List;"))
	private List<FormattedCharSequence> crashcushion$tabText(Font font, FormattedText text, int width,
			Operation<List<FormattedCharSequence>> original) {
		if (text == crashcushion$cutHeader || text == crashcushion$cutFooter) {
			TextGuard.hit(Alert.TEXT_CUT, Why.TAB_HEADER);
			if (text == crashcushion$cutHeader) crashcushion$cutHeader = null;
			else crashcushion$cutFooter = null;
		}
		return original.call(font, text, width);
	}

	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/scores/ReadOnlyScoreInfo;formatValue(Lnet/minecraft/network/chat/numbers/NumberFormat;)Lnet/minecraft/network/chat/MutableComponent;"))
	private MutableComponent crashcushion$score(MutableComponent score) {
		return TextGuard.clipScore(score);
	}

	@ModifyReturnValue(method = "getNameForDisplay", at = @At("RETURN"))
	private Component crashcushion$clip(Component name) {
		return TextGuard.clipTabName(name);
	}
}
