package com.crashcushion.mixin;

import net.minecraft.network.protocol.common.ClientboundStoreCookiePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.client.multiplayer.CommonListenerCookie;
import net.minecraft.client.multiplayer.ClientConfigurationPacketListenerImpl;
import net.minecraft.client.multiplayer.PlayerInfo;
import java.util.UUID;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.HashMap;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.chat.Component;
import net.minecraft.network.Connection;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.crashcushion.guard.NestingGuard;
import com.crashcushion.guard.ConnectionGuard;
import com.crashcushion.CrashCushion;
import net.minecraft.network.DisconnectionDetails;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.crashcushion.guard.FreezeGuard;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.gui.screens.dialog.DialogConnectionAccess;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.core.Holder;
import com.crashcushion.Config;
import com.crashcushion.guard.DialogGuard;
import com.crashcushion.guard.PacketGuard;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ClientboundShowDialogPacket;
import net.minecraft.network.protocol.common.ClientboundClearDialogPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ClientCommonPacketListenerImplMixin {
	@Inject(
		method = "handleShowDialog",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
			shift = At.Shift.AFTER
		),
		cancellable = true
	)
	private void crashcushion$dialog(ClientboundShowDialogPacket packet, CallbackInfo ci) {
		DialogGuard.forgetWaiting();
		if (!Config.allowDialogs || !DialogGuard.tooFast()) return; // showDialog blocks it if they're off
		ci.cancel();
		DialogGuard.waitForRoom((ClientCommonPacketListenerImpl) (Object) this, packet);
	}

	@Inject(method = "handleClearDialog", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V", shift = At.Shift.AFTER))
	private void crashcushion$forgetWaiting(ClientboundClearDialogPacket packet, CallbackInfo ci) {
		DialogGuard.forgetWaiting();
	}

	// Every dialog ends up here: from the server, a click on text, the pause menu or another dialog.
	@Inject(method = "showDialog(Lnet/minecraft/core/Holder;Lnet/minecraft/client/gui/screens/dialog/DialogConnectionAccess;Lnet/minecraft/client/gui/screens/Screen;)V", at = @At("HEAD"), cancellable = true)
	private void crashcushion$anyDialog(Holder<Dialog> dialog, DialogConnectionAccess access, @Nullable Screen screen, CallbackInfo ci) {
		if (DialogGuard.block(dialog.value())) ci.cancel();
	}

	@Shadow @Final protected Connection connection;
	@Shadow @Final protected Map<Identifier, byte[]> serverCookies;

	// In the order they came, see OldPlayers.
	@ModifyExpressionValue(method = "<init>", at = @At(value = "NEW", target = "java/util/HashMap"))
	private HashMap<UUID, PlayerInfo> crashcushion$inOrder(HashMap<UUID, PlayerInfo> players, @Local(argsOnly = true) CommonListenerCookie cookie) {
		return new LinkedHashMap<>(cookie.seenPlayers());
	}

	// Up to 5 KB each, and they're kept until you leave. More than this is no use to a server.
	@Inject(method = "handleStoreCookie", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V", shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$limitCookies(ClientboundStoreCookiePacket packet, CallbackInfo ci) {
		if (Config.vanillaCrashFixes && this.serverCookies.size() >= 1024 && !this.serverCookies.containsKey(packet.key())) ci.cancel();
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void crashcushion$connected(CallbackInfo ci) {
		if ((Object) this instanceof ClientConfigurationPacketListenerImpl) DialogGuard.forgetBlocked();
		ConnectionGuard.onListener(connection);
	}

	@Inject(method = "send", at = @At("HEAD"), cancellable = true)
	private void crashcushion$canSend(Packet<?> packet, CallbackInfo ci) {
		if (Config.vanillaCrashFixes && PacketGuard.refused(packet)) ci.cancel();
	}

	// vanilla only says "Network Protocol Error"
	@Inject(method = "onPacketError", at = @At("HEAD"), cancellable = true)
	private void crashcushion$sayWhy(Packet<?> packet, Exception error, CallbackInfo ci) {
		if (!(error instanceof NestingGuard.TooDeep)) return;
		CrashCushion.LOGGER.error("Disconnecting, a packet is nested too deep: {}", packet.type(), error);
		ConnectionGuard.close(connection, Component.translatable("crashcushion.nested"));
		ci.cancel();
	}

	@ModifyExpressionValue(method = "createDisconnectScreen", at = @At(value = "FIELD", target = "Lnet/minecraft/client/multiplayer/ClientCommonPacketListenerImpl;GENERIC_DISCONNECT_MESSAGE:Lnet/minecraft/network/chat/Component;"))
	private Component crashcushion$title(Component title, @Local(argsOnly = true) DisconnectionDetails details) {
		return ConnectionGuard.closed(details.reason()) ? Component.translatable("crashcushion.kicked") : title;
	}

	@WrapMethod(method = "onDisconnect")
	private void crashcushion$finishLeaving(DisconnectionDetails details, Operation<Void> original) {
		FreezeGuard.finish(() -> original.call(ConnectionGuard.explain(details)));
	}
}
