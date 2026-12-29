package com.crashcushion.mixin;

import com.crashcushion.Config;
import com.crashcushion.guard.TextGuard;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A command can make a line longer than you can type. Closing the editor sends it back, and that disconnects you.
// Sending nothing would keep the sign reserved for you.
@Mixin(AbstractSignEditScreen.class)
public abstract class AbstractSignEditScreenMixin {
	@Shadow @Final private String[] messages;

	@Inject(method = "removed", at = @At("HEAD"))
	private void crashcushion$fitInPacket(CallbackInfo ci) {
		if (!Config.vanillaCrashFixes) return;
		for (int i = 0; i < messages.length; i++) if (messages[i].length() > 384) messages[i] = TextGuard.head(messages[i], 384);
	}
}
