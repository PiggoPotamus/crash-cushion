package com.crashcushion.mixin.network;

import com.crashcushion.config.Config;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.util.StringUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// The server disconnects you for letters you can't type, like the section sign or a line break. A dialog button or a suggestion
// can still put them in a command. They're left out before it's signed, so the command itself always gets sent.
@Mixin(ClientPacketListener.class)
public abstract class SendCommandMixin {
	@ModifyVariable(method = {"sendCommand", "sendUnattendedCommand"}, at = @At("HEAD"), argsOnly = true)
	private String crashcushion$onlyAllowedLetters(String command) {
		return Config.vanillaCrashFixes ? StringUtil.filterText(command) : command;
	}
}
