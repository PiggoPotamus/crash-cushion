package com.crashcushion.mixin.text;

import com.crashcushion.guard.text.TextGuard;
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
		String problem = TextGuard.problem((Component) this, false);
		return TextGuard.read(problem, reader, reader::accept, () -> read.call(reader));
	}

	@WrapMethod(
		method = "visit(Lnet/minecraft/network/chat/FormattedText$StyledContentConsumer;Lnet/minecraft/network/chat/Style;)Ljava/util/Optional;"
	)
	private <T> Optional<T> crashcushion$readStyled(FormattedText.StyledContentConsumer<T> reader, Style style,
			Operation<Optional<T>> read) {
		if (TextGuard.onlyMeasured((Component) this)) return Optional.empty();
		if (!TextGuard.checksComponent(reader)) return read.call(reader, style);
		String problem = TextGuard.problem((Component) this, style.isObfuscated());
		return TextGuard.read(problem, reader, warning -> reader.accept(Style.EMPTY.withColor(ChatFormatting.RED), warning), () -> read.call(reader, style));
	}
}
