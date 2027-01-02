package com.crashcushion.mixin.screen;

import com.crashcushion.config.Config;
import com.crashcushion.guard.text.TextGuard;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A command can make a line longer than you can type. Closing the editor sends it back, and that disconnects you.
// Sending nothing would keep the sign reserved for you.
@Mixin(AbstractSignEditScreen.class)
public abstract class AbstractSignEditScreenMixin {
	@Unique private static final int MAX_LETTERS = 384;

	@Shadow @Final private String[] messages;

	@Inject(method = "removed", at = @At("HEAD"))
	private void crashcushion$fitInPacket(CallbackInfo ci) {
		if (!Config.vanillaCrashFixes) return;
		for (int i = 0; i < messages.length; i++) if (messages[i].length() > MAX_LETTERS) messages[i] = TextGuard.head(messages[i], MAX_LETTERS);
	}
}
