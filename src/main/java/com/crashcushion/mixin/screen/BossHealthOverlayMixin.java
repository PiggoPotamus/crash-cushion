package com.crashcushion.mixin.screen;

import com.crashcushion.guard.text.TextGuard;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// Boss names have the same limit as titles.
@Mixin(targets = "net.minecraft.client.gui.components.BossHealthOverlay$1")
public abstract class BossHealthOverlayMixin {
	@ModifyArg(
		method = "add",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/LerpingBossEvent;<init>(Ljava/util/UUID;Lnet/minecraft/network/chat/Component;FLnet/minecraft/world/BossEvent$BossBarColor;Lnet/minecraft/world/BossEvent$BossBarOverlay;ZZZ)V"
		),
		index = 1
	)
	private Component crashcushion$addName(Component name) {
		return TextGuard.clipTitle(name);
	}

	@ModifyArg(
		method = "updateName",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/components/LerpingBossEvent;setName(Lnet/minecraft/network/chat/Component;)V"
		)
	)
	private Component crashcushion$updateName(Component name) {
		return TextGuard.clipTitle(name);
	}
}
