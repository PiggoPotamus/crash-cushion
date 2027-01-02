package com.crashcushion.guard.item;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.TokenBucket;
import com.crashcushion.guard.recover.FreezeGuard;
import com.crashcushion.mixin.world.ClientLevelAccessor;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundMapItemDataPacket;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jspecify.annotations.Nullable;

// New maps over the limit wait here. The server sends the whole picture only once, so a dropped one
// would stay blank. Client thread only.
public final class WaitingMaps {
	private static final int SIZE = 128;
	private static final LinkedHashMap<MapId, Waiting> WAITING = new LinkedHashMap<>(); // oldest first
	private static final TokenBucket NEW_MAPS = new TokenBucket();
	private static boolean releasing;

	// Everything the server said about one map, as one packet. So a lot of small changes can't pile up.
	private static final class Waiting {
		private final ClientboundMapItemDataPacket first;
		private Optional<List<MapDecoration>> icons;
		private @Nullable MapItemSavedData picture;

		Waiting(ClientboundMapItemDataPacket first) {
			this.first = first;
			icons = first.decorations();
		}

		void add(ClientLevel level, ClientboundMapItemDataPacket packet) {
			if (packet.decorations().isPresent()) icons = packet.decorations();
			if (packet.colorPatch().isEmpty()) return;
			if (picture == null) {
				picture = MapItemSavedData.createForClient(first.scale(), first.locked(), level.dimension());
				if (first.colorPatch().isPresent()) first.colorPatch().get().applyToMap(picture);
			}
			packet.colorPatch().get().applyToMap(picture);
		}

		ClientboundMapItemDataPacket packet() {
			Optional<MapItemSavedData.MapPatch> colors = picture == null ? first.colorPatch()
				: Optional.of(new MapItemSavedData.MapPatch(0, 0, SIZE, SIZE, picture.colors));
			return new ClientboundMapItemDataPacket(first.mapId(), first.scale(), first.locked(), icons, colors);
		}
	}

	private WaitingMaps() {}

	// true = it waits for a later tick, or there are too many
	public static boolean hold(ClientLevel level, ClientboundMapItemDataPacket packet) {
		if (releasing) return false;
		Waiting waiting = WAITING.get(packet.mapId());
		if (waiting != null) {
			waiting.add(level, packet);
			return true;
		}
		if (!Config.mapGuard || level.getMapData(packet.mapId()) != null) return false;
		int stored = stored(level) + WAITING.size();
		if (WAITING.isEmpty() && takeNewMap(stored)) return false;
		if (stored < Config.mapMaxStored) WAITING.put(packet.mapId(), new Waiting(packet));
		else Alert.MAP.hit(Why.MAPS); // the others only come later
		return true;
	}

	// Changing dimension keeps the maps, so the waiting ones stay too.
	public static void tick(Minecraft mc) {
		if (WAITING.isEmpty()) return;
		if (mc.level == null) {
			clear();
			return;
		}
		ClientPacketListener listener = mc.getConnection();
		if (listener == null) return;
		releasing = true;
		try {
			while (!WAITING.isEmpty() && takeNewMap(stored(mc.level))) {
				ClientboundMapItemDataPacket packet = WAITING.pollFirstEntry().getValue().packet();
				FreezeGuard.late(listener, packet, () -> listener.handleMapItemData(packet));
			}
		} finally {
			releasing = false;
		}
	}

	public static void clear() {
		WAITING.clear();
		NEW_MAPS.reset();
	}

	private static int stored(ClientLevel level) {
		return level instanceof ClientLevelAccessor maps ? maps.crashcushion$mapData().size() : 0;
	}

	public static boolean takeNewMap(int stored) {
		int perSecond = Config.mapMaxNewPerSecond;
		return !Config.mapGuard || stored < Config.mapMaxStored && NEW_MAPS.tryTake(perSecond, perSecond);
	}
}
