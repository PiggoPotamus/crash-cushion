package com.crashcushion.guard;

import com.crashcushion.Config;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

// Entities that move look at everything near them to bump into, so a pile gets slower with the square of its
// size: 5000 experience orbs around you took over a second a tick. Once that has used up its time for this tick,
// the rest don't bump into each other. The server decides where they really are anyway.
// Moving through blocks, looking for water and bells have a time of their own, and small ones another,
// so a huge slime can't take it from your cows.
public final class CrowdGuard {
	private static final long MAX_NANOS_PER_TICK = 10_000_000; // a slow frame can have ten ticks
	private static final int SMALL = 64; // blocks. A cow has about 10

	private static boolean ticking; // only client thread
	private static long spent;
	private static long workedSmall;
	private static long workedBig;

	private CrowdGuard() {}

	public static void tick(Runnable work) {
		startTick();
		during(work);
	}

	// blocks have the same time as the entities before them
	public static void during(Runnable work) {
		setTicking(true);
		try {
			work.run();
		} finally {
			setTicking(false);
		}
	}

	public static void startTick() {
		spent = 0;
		workedSmall = 0;
		workedBig = 0;
		setTicking(true);
	}

	public static void setTicking(boolean now) {
		ticking = now && Config.entityGuard;
	}

	public static <T extends Entity> List<T> near(@Nullable Entity asking, Supplier<List<T>> search, Supplier<List<T>> onlyYou) {
		if (!ticking) return search.get();
		if (spent > MAX_NANOS_PER_TICK && !movedByYou(asking)) return onlyYou.get();
		long start = System.nanoTime();
		List<T> found = search.get();
		spent += System.nanoTime() - start;
		return found;
	}

	// You and what you ride, so pistons and geysers still move you. Other mods may change the list, like vanilla's.
	public static <T extends Entity> List<T> onlyYou(EntityTypeTest<Entity, T> type, AABB box, Predicate<? super T> selector) {
		List<T> found = new ArrayList<>();
		for (Entity entity = Minecraft.getInstance().player; entity != null; entity = entity.getVehicle()) {
			T wanted = type.tryCast(entity);
			if (wanted != null && entity.getBoundingBox().intersects(box) && selector.test(wanted)) found.add(wanted);
		}
		return found;
	}

	// true = no time left for it in this tick. If not, call start() before it and worked() after it
	public static boolean skip(@Nullable Entity entity, double blocks) {
		boolean late = blocks > SMALL ? workedBig > MAX_NANOS_PER_TICK : workedSmall > 2 * MAX_NANOS_PER_TICK;
		return late && Config.entityGuard && !movedByYou(entity);
	}

	// without looking for entities in between, that's counted already
	public static long start() {
		return System.nanoTime() - spent;
	}

	public static void worked(long start, double blocks) {
		if (blocks > SMALL) workedBig += start() - start;
		else workedSmall += start() - start;
	}

	// what you ride moves on your client first
	private static boolean movedByYou(@Nullable Entity entity) {
		Player you = Minecraft.getInstance().player;
		return entity != null && you != null && (entity == you || entity.hasIndirectPassenger(you));
	}
}
