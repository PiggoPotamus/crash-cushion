package com.crashcushion.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import com.crashcushion.guard.PacketGuard;
import com.crashcushion.guard.TextGuard;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
	@ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V", at = @At("HEAD"), argsOnly = true)
	private Component crashcushion$limitParts(Component message) {
		return TextGuard.chat(message);
	}

	@WrapMethod(method = "addMessageToDisplayQueue")
	private void crashcushion$display(GuiMessage message, Operation<Void> original) {
		var before = TextGuard.reading(TextGuard.Source.CHAT);
		try {
			original.call(message);
		} finally {
			TextGuard.reading(before);
		}
	}

	@Inject(method = "logChatMessage", at = @At(value = "INVOKE", target = "Lnet/minecraft/Optionull;map(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"), cancellable = true)
	private void crashcushion$limitLog(CallbackInfo ci, @Local String message) {
		if (PacketGuard.skipLog(message.length())) ci.cancel();
	}
}
