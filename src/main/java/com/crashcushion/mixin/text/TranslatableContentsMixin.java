package com.crashcushion.mixin.text;

import com.crashcushion.guard.text.TextGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(TranslatableContents.class)
public abstract class TranslatableContentsMixin {
	// for translations read on their own, or when only translations are checked
	@WrapMethod(method = "visit(Lnet/minecraft/network/chat/FormattedText$ContentConsumer;)Ljava/util/Optional;")
	private <T> Optional<T> crashcushion$readPlain(FormattedText.ContentConsumer<T> reader, Operation<Optional<T>> read) {
		if (!TextGuard.checksTranslation(reader)) return read.call(reader);
		String problem = TextGuard.problem((TranslatableContents) (Object) this, false);
		return TextGuard.read(problem, reader, reader::accept, () -> read.call(reader));
	}

	@WrapMethod(
		method = "visit(Lnet/minecraft/network/chat/FormattedText$StyledContentConsumer;Lnet/minecraft/network/chat/Style;)Ljava/util/Optional;"
	)
	private <T> Optional<T> crashcushion$readStyled(FormattedText.StyledContentConsumer<T> reader, Style style,
			Operation<Optional<T>> read) {
		if (!TextGuard.checksTranslation(reader)) return read.call(reader, style);
		String problem = TextGuard.problem((TranslatableContents) (Object) this, style.isObfuscated());
		return TextGuard.read(problem, reader, warning -> reader.accept(Style.EMPTY.withColor(ChatFormatting.RED), warning), () -> read.call(reader, style));
	}
}
