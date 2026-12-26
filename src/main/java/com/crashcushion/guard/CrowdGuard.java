package com.crashcushion.guard;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

// Entities that move look at everything near them to bump into, so a pile gets slower with the square of its
// size: 5000 experience orbs around you took over a second a tick. Once that has used up its time for this tick,
// the rest don't bump into each other. The server decides where they really are anyway.
public final class CrowdGuard {
	private static final long MAX_NANOS_PER_TICK = 10_000_000; // a slow frame can have ten ticks

	private static boolean ticking; // only client thread
	private static long spent;

	private CrowdGuard() {}

	public static void startTick() {
		ticking = Config.entityGuard;
		spent = 0;
	}

	public static void endTick() {
		ticking = false;
	}

	public static List<Entity> near(@Nullable Entity asking, Supplier<List<Entity>> search) {
		if (!ticking) return search.get();
		if (spent > MAX_NANOS_PER_TICK && !movedByYou(asking)) {
			Alert.ENTITY_CROWD.hit();
			return List.of();
		}
		long start = System.nanoTime();
		List<Entity> found = search.get();
		spent += System.nanoTime() - start;
		return found;
	}

	// what you ride moves on your client first
	private static boolean movedByYou(@Nullable Entity entity) {
		Player you = Minecraft.getInstance().player;
		return entity != null && you != null && (entity == you || entity.hasIndirectPassenger(you));
	}
}
