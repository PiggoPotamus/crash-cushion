package com.crashcushion.mixin.screen;

import com.crashcushion.config.Config;
import com.crashcushion.guard.text.TextGuard;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatListener.class)
public abstract class ChatListenerMixin {
	// The game reads all of it a few times before it's added to the chat.
	@ModifyVariable(method = "handleSystemMessage", at = @At("HEAD"), argsOnly = true)
	private Component crashcushion$limit(Component message, Component same, boolean actionBar) {
		return actionBar ? message : TextGuard.chat(message); // true is the action bar here
	}

	// The last 1024 messages are kept for reporting players, but only what players wrote is ever read from there.
	@ModifyVariable(method = "logSystemMessage", at = @At("HEAD"), argsOnly = true)
	private Component crashcushion$dontKeep(Component message) {
		return Config.chatGuard || Config.textGuard ? Component.empty() : message;
	}
}
