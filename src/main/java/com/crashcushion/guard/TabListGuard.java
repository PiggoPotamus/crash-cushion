package com.crashcushion.guard;

import com.crashcushion.Config;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import net.minecraft.client.multiplayer.PlayerInfo;

// Holding Tab sorts every listed player each frame to show the top 80. A server or command block
// creation that lists tens of thousands of players drops the client to single digit FPS while the
// list is open. The order only changes when the player list does, so the sorted list is cached and
// rebuilt after a change (an add, a removal, or a game mode / listing update).
public final class TabListGuard {
	// Only the client thread reads or writes these: player info packets and the overlay both run there.
	private static long version;
	private static long cachedVersion = -1;
	private static List<PlayerInfo> cached;
	private static long rebuilds;

	private TabListGuard() {}

	// the client player list was added to, removed from or updated
	public static void changed() {
		version++;
	}

	public static List<PlayerInfo> players(Operation<List<PlayerInfo>> original) {
		if (!Config.nameLimits) return original.call();
		if (cachedVersion == version && cached != null) return cached;
		cached = original.call();
		cachedVersion = version;
		rebuilds++;
		return cached;
	}

	// how many times the list has actually been rebuilt, for the regression test
	public static long rebuilds() {
		return rebuilds;
	}
}
