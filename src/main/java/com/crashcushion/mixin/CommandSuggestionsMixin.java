package com.crashcushion.mixin;

import com.crashcushion.Alert;
import com.crashcushion.guard.PacketGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.brigadier.suggestion.Suggestions;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// The server says which letters its suggestions replace. If you didn't type that many, pressing Tab crashes.
@Mixin(CommandSuggestions.class)
public abstract class CommandSuggestionsMixin {
	@Shadow @Final private EditBox input;

	@ModifyExpressionValue(method = "showSuggestions", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;join()Ljava/lang/Object;"))
	private Object crashcushion$checkRange(Object suggestions) {
		if (!PacketGuard.badSuggestions((Suggestions) suggestions, input.getValue().length())) return suggestions;
		Alert.PACKET.hit();
		return Suggestions.empty().join();
	}
}
