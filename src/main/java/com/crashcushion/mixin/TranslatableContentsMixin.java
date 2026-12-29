package com.crashcushion.mixin;

import com.crashcushion.CrashCushion;
import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.crashcushion.guard.TextGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(TranslatableContents.class)
public abstract class TranslatableContentsMixin {
	@Shadow private List<FormattedText> decomposedParts;

	// Vanilla already handles ordinary format errors. Isolate failures in the
	// translation itself, never exceptions thrown by downstream text visitors.
	@WrapMethod(method = "decompose")
	private void crashcushion$format(Operation<Void> original) {
		try {
			original.call();
		} catch (IllegalArgumentException | ClassCastException | IndexOutOfBoundsException malformed) {
			if (!Config.textGuard || !CrashCushion.onClientThread()) throw malformed;
			decomposedParts = List.of(FormattedText.of("[Invalid translation]"));
			TextGuard.hit(Alert.TEXT);
		}
	}

	// for translations read on their own, or when only translations are checked
	@WrapMethod(method = "visit(Lnet/minecraft/network/chat/FormattedText$ContentConsumer;)Ljava/util/Optional;")
	private <T> Optional<T> crashcushion$readPlain(FormattedText.ContentConsumer<T> reader, Operation<Optional<T>> read) {
		if (!TextGuard.checksTranslation(reader)) return read.call(reader);
		String warning = TextGuard.problem((TranslatableContents) (Object) this, false);
		if (warning != null) return reader.accept(warning);
		Object before = TextGuard.approve(reader);
		try {
			return read.call(reader);
		} finally {
			TextGuard.approve(before);
		}
	}

	@WrapMethod(method = "visit(Lnet/minecraft/network/chat/FormattedText$StyledContentConsumer;Lnet/minecraft/network/chat/Style;)Ljava/util/Optional;")
	private <T> Optional<T> crashcushion$readStyled(FormattedText.StyledContentConsumer<T> reader, Style style, Operation<Optional<T>> read) {
		if (!TextGuard.checksTranslation(reader)) return read.call(reader, style);
		String warning = TextGuard.problem((TranslatableContents) (Object) this, style.isObfuscated());
		if (warning != null) return reader.accept(Style.EMPTY.withColor(ChatFormatting.RED), warning);
		Object before = TextGuard.approve(reader);
		try {
			return read.call(reader, style);
		} finally {
			TextGuard.approve(before);
		}
	}
}
