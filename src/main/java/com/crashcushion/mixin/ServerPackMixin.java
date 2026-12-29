package com.crashcushion.mixin;

import com.crashcushion.Config;
import com.crashcushion.guard.PackLimits;
import java.net.URL;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Says that the pack of a server is loaded without even downloading it. The same while joining and playing.
@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ServerPackMixin {
	@Shadow @Final protected Connection connection;
	@Shadow @Final protected Minecraft minecraft;

	@Shadow
	private static @Nullable URL parseResourcePackUrl(String url) {
		throw new AssertionError();
	}

	@Inject(
		method = "handleResourcePackPush",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V",
			shift = At.Shift.AFTER
		),
		cancellable = true
	)
	private void crashcushion$skipPack(ClientboundResourcePackPushPacket packet, CallbackInfo ci) {
		if (Config.vanillaCrashFixes && minecraft.gui.screen() instanceof PackLimits.Question question && question.crashcushion$packs() >= PackLimits.MAX_WAITING) {
			// the server gets an answer, and one that doesn't kick you
			connection.send(new ServerboundResourcePackPacket(packet.id(), ServerboundResourcePackPacket.Action.FAILED_DOWNLOAD));
			ci.cancel();
			return;
		}
		if (!Config.skipServerPacks || parseResourcePackUrl(packet.url()) == null) return; // vanilla complains about a bad link
		UUID id = packet.id();
		connection.send(new ServerboundResourcePackPacket(id, ServerboundResourcePackPacket.Action.ACCEPTED));
		connection.send(new ServerboundResourcePackPacket(id, ServerboundResourcePackPacket.Action.DOWNLOADED));
		connection.send(new ServerboundResourcePackPacket(id, ServerboundResourcePackPacket.Action.SUCCESSFULLY_LOADED));
		ci.cancel();
	}
}
