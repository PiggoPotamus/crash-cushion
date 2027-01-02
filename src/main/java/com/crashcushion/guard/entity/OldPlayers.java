package com.crashcushion.guard.entity;

import com.crashcushion.mixin.network.ClientPacketListenerAccessor;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.client.Minecraft;

// The game remembers every player who was ever around, and a server can make up as many as it likes.
// Whoever is in the tab list or the world stays, and the newest of the others.
public final class OldPlayers {
	private static final int MAX = 10_000;

	private OldPlayers() {}

	// the map has to be in the order they came
	public static <K, V> void forget(Map<K, V> known, Function<Map.Entry<K, V>, UUID> id) {
		Minecraft mc = Minecraft.getInstance();
		Set<UUID> online = mc.getConnection() == null ? Set.of()
			: ((ClientPacketListenerAccessor) mc.getConnection()).crashcushion$playerInfo().keySet();
		if (known.size() < MAX + 1000 + online.size() + (mc.level == null ? 0 : mc.level.players().size())) return; // a thousand at a time
		Set<UUID> here = new HashSet<>(online);
		if (mc.level != null) for (var player : mc.level.players()) here.add(player.getUUID());
		int left = 0;
		for (var player : known.entrySet()) if (!here.contains(id.apply(player))) left++;
		for (var all = known.entrySet().iterator(); left > MAX && all.hasNext();) {
			if (here.contains(id.apply(all.next()))) continue;
			all.remove();
			left--;
		}
	}
}
