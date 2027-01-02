package com.crashcushion.mixin.text;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.text.TextGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import java.util.LinkedList;
import java.util.List;
import net.minecraft.client.StringSplitter;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSink;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// The rest of the text is copied for every line, so 50000 line breaks take half a second. Fixed in 26.4.
@Mixin(StringSplitter.class)
public abstract class StringSplitterMixin {
	@Unique private static final int MAX_LINES = 1024;
	@Unique private static final String SPLIT = "splitLines(Lnet/minecraft/network/chat/FormattedText;ILnet/minecraft/network/chat/Style;Ljava/util/function/BiConsumer;)V";

	// The parts it's done with are removed from the front one by one, and in an array all the others move up each time.
	@ModifyArg(
		method = SPLIT,
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/StringSplitter$FlatComponents;<init>(Ljava/util/List;)V")
	)
	private List<?> crashcushion$quickToRemove(List<?> parts) {
		return new LinkedList<>(parts);
	}

	@WrapOperation(
		method = SPLIT,
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/util/StringDecomposer;iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z"
		)
	)
	private boolean crashcushion$stop(String text, int from, Style style, Style reset, FormattedCharSink line,
			Operation<Boolean> original, @Share("lines") LocalIntRef lines) {
		if (lines.get() == MAX_LINES && Config.textGuard) return true;
		boolean end = original.call(text, from, style, reset, line);
		if (!end) lines.set(lines.get() + 1);
		return end;
	}

	@ModifyExpressionValue(
		method = SPLIT,
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/StringSplitter$FlatComponents;getRemainder()Lnet/minecraft/network/chat/FormattedText;"
		)
	)
	private @Nullable FormattedText crashcushion$dropRest(@Nullable FormattedText rest, @Share("lines") LocalIntRef lines) {
		if (lines.get() != MAX_LINES || rest == null || !Config.textGuard) return rest;
		TextGuard.hit(Alert.TEXT_CUT, Why.TEXT_LINES);
		return null;
	}
}
