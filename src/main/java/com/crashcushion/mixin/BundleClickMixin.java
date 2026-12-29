package com.crashcushion.mixin;

import com.crashcushion.CrashCushion;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A bundle that can't be added up fails on the server too, and that stops updating your inventory until the next click.
// Nothing moved here, so it doesn't have to know.
@Mixin(MultiPlayerGameMode.class)
public abstract class BundleClickMixin {
	@Inject(method = "handleContainerInput", at = @At("HEAD"))
	private void crashcushion$newClick(CallbackInfo ci) {
		CrashCushion.bundleClickRejected = false;
	}

	@WrapOperation(method = "handleContainerInput", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
	private void crashcushion$dontSend(ClientPacketListener connection, Packet<?> click, Operation<Void> original) {
		if (!CrashCushion.bundleClickRejected) original.call(connection, click);
	}
}
