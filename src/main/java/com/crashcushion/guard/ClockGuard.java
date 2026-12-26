package com.crashcushion.guard;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.clock.ClockNetworkState;

public final class ClockGuard {
	private ClockGuard() {}

	// Leave the server's game time and all healthy clocks intact. Copy
	// only when a bad entry needs removing from a possibly immutable map.
	public static <K> Map<K, ClockNetworkState> filter(Map<K, ClockNetworkState> updates) {
		if (!Config.vanillaCrashFixes) return updates;
		Map<K, ClockNetworkState> filtered = null;
		for (var entry : updates.entrySet()) {
			ClockNetworkState clock = entry.getValue();
			if (Float.isFinite(clock.partialTick()) && Float.isFinite(clock.rate())) continue;
			if (filtered == null) filtered = new LinkedHashMap<>(updates);
			filtered.remove(entry.getKey());
			Alert.PACKET.hit();
		}
		return filtered == null ? updates : filtered;
	}
}
