package com.crashcushion.mixin;

import com.crashcushion.guard.TextGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;

// Measures a component once, before the first read. Its siblings and arguments go straight through.
@Mixin(Component.class)
public interface ComponentMixin {
	@WrapMethod(method = "visit(Lnet/minecraft/network/chat/FormattedText$ContentConsumer;)Ljava/util/Optional;")
	private <T> Optional<T> crashcushion$readPlain(FormattedText.ContentConsumer<T> reader, Operation<Optional<T>> read) {
		if (TextGuard.onlyMeasured((Component) this)) return Optional.empty();
		if (!TextGuard.checksComponent(reader)) return read.call(reader);
		String warning = TextGuard.problem((Component) this, false);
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
		if (TextGuard.onlyMeasured((Component) this)) return Optional.empty();
		if (!TextGuard.checksComponent(reader)) return read.call(reader, style);
		String warning = TextGuard.problem((Component) this, style.isObfuscated());
		if (warning != null) return reader.accept(Style.EMPTY.withColor(ChatFormatting.RED), warning);
		Object before = TextGuard.approve(reader);
		try {
			return read.call(reader, style);
		} finally {
			TextGuard.approve(before);
		}
	}
}
