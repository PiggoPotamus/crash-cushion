package com.crashcushion.guard.network;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundSetBeaconPacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import org.jspecify.annotations.Nullable;

// Holds back packets that the server would disconnect you for.
public final class KickGuard {
	private static volatile @Nullable Thread readingLikeServer;

	private KickGuard() {}

	// The server disconnects you for these: they don't fit, or it can't read them. A click on a text can send most of them.
	public static boolean refused(Packet<?> packet) {
		if (packet instanceof ServerboundSetCreativeModeSlotPacket item) return itemRefused(item);
		if (!Config.vanillaCrashFixes) return false;
		boolean refused = switch (packet) {
			case ServerboundChatCommandPacket command -> command.command().length() > FriendlyByteBuf.MAX_STRING_LENGTH;
			case ServerboundSetBeaconPacket beacon -> beaconTooWeak(beacon);
			case ServerboundCustomClickActionPacket click -> !readable(click);
			default -> false;
		};
		if (refused) Alert.PACKET.hit(Why.WOULD_KICK);
		return refused;
	}

	// Opening the creative inventory sends every item you have, and the chunk ban fix lets you have some the server can't read.
	private static boolean itemRefused(ServerboundSetCreativeModeSlotPacket packet) {
		if (!Config.creativeKickFix || !ConnectionGuard.remote() || readable(packet)) return false;
		Alert.PACKET.hit(Why.CREATIVE_ITEM);
		return true;
	}

	// The screen lets you take effects from before the beacon lost its base, and the server disconnects you for it.
	private static boolean beaconTooWeak(ServerboundSetBeaconPacket packet) {
		Player you = Minecraft.getInstance().player;
		return you != null && you.containerMenu instanceof BeaconMenu menu
			&& !BeaconBlockEntity.validateEffects(packet.primary().orElse(null), packet.secondary().orElse(null), menu.getLevels());
	}

	private static boolean readable(ServerboundCustomClickActionPacket click) {
		ByteBuf bytes = Unpooled.buffer();
		try {
			ServerboundCustomClickActionPacket.STREAM_CODEC.encode(bytes, click);
			ServerboundCustomClickActionPacket.STREAM_CODEC.decode(bytes);
			return true;
		} catch (RuntimeException e) {
			return false;
		} finally {
			bytes.release();
		}
	}

	private static boolean readable(ServerboundSetCreativeModeSlotPacket item) {
		Player you = Minecraft.getInstance().player;
		if (you == null) return true;
		ByteBuf bytes = Unpooled.buffer();
		var buffer = new RegistryFriendlyByteBuf(bytes, you.registryAccess());
		readingLikeServer = Thread.currentThread();
		try {
			ServerboundSetCreativeModeSlotPacket.STREAM_CODEC.encode(buffer, item);
			ServerboundSetCreativeModeSlotPacket.STREAM_CODEC.decode(buffer);
			return true;
		} catch (RuntimeException e) {
			return false;
		} finally {
			readingLikeServer = null;
			bytes.release();
		}
	}

	// with the size limits of vanilla
	public static boolean readsLikeServer() {
		return readingLikeServer == Thread.currentThread();
	}
}
