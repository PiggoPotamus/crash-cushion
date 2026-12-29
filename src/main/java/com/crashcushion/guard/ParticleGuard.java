package com.crashcushion.guard;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.crashcushion.TokenBucket;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;

// Keeps particle work bounded along every route it can arrive by: whole incoming packets, the
// particle count a packet asks for, effects the client spawns on its own, firework sparks, lingering
// clouds, block "level events", geysers and guardian beams. A handful of individually expensive
// emitters are capped by how many may be alive at once. Everything here is inert when the particle
// protection is switched off.
public final class ParticleGuard {
	private static final int SCREEN_CAP = 16384;      // the renderer never shows more than this at once
	private static final int SOUND_EVENT_CEILING = 2000; // level event ids below this are sound-only
	private static final int CLOUD_BUDGET_PER_TICK = 8192;
	private static final int GEYSER_CAP = 64;
	private static final int BEAM_RANGE = 256;
	private static final int CUBE_FACES = 6;
	private static final int SMALL_MOVE = 125; // blocks looked at when going 2 blocks a tick in every direction
	private static final int MAX_MOVE = 4096;
	private static final int MOVE_BUDGET_PER_TICK = 262144;

	private static final TokenBucket incomingPackets = new TokenBucket();
	private static final TokenBucket packetCounts = new TokenBucket();
	private static final TokenBucket localParticles = new TokenBucket();
	private static final TokenBucket fireworkSparks = new TokenBucket();

	private static int cloudParticlesThisTick;
	private static int levelEventsThisTick;

	private static final EmitterSlots elderGuardians = new EmitterSlots(1, 31);
	private static final EmitterSlots explosions = new EmitterSlots(256, 9); // about 12000 particles, 3 ms a frame up close
	private static final EmitterSlots gusts = new EmitterSlots(16, 9);
	private static long engineTicks;
	private static double movesLeft = MOVE_BUDGET_PER_TICK;

	// Set while a particle packet is applied. Its particles are paid for by beginPacket, so the
	// allowance for local particles must not charge them again.
	private static boolean inPacket;
	private static int packetCount = Integer.MAX_VALUE;

	private ParticleGuard() {}

	// --- per-tick and reset bookkeeping

	public static synchronized void reset() {
		incomingPackets.reset();
		packetCounts.reset();
		localParticles.reset();
		fireworkSparks.reset();
		movesLeft = MOVE_BUDGET_PER_TICK;
		clearEmitters();
		tick();
	}

	public static void tick() {
		cloudParticlesThisTick = 0;
		levelEventsThisTick = 0;
	}

	// --- incoming particle packets

	// Rate-limits whole packets on the network thread. The client-side callback a packet schedules
	// keeps its own, separate count allowance (see beginPacket), so this only charges the dispatch.
	public static synchronized boolean allowIncoming() {
		if (!Config.particles) return true;
		int rate = Config.particlePacketsPerSecond;
		return incomingPackets.tryTake(rate, rate) || hit();
	}

	// Pays for the particles of one packet. False if it should be skipped.
	public static boolean beginPacket(int count) {
		packetCount = Integer.MAX_VALUE;
		if (Config.particles) {
			// a count of 0 means one particle with an exact motion
			packetCount = count < 0 ? 0 : spend(count == 0 ? 1 : count);
			if (packetCount == 0) return hit();
		}
		inPacket = true;
		return true;
	}

	private static int spend(int count) {
		double perSecond = Config.particleMaxPerWindow * 1000.0 / Config.particleWindowMs;
		packetCounts.refill(Config.particleMaxPerWindow, perSecond);
		int paid = (int) Math.min(Math.min(count, Config.particleMaxPerPacket), packetCounts.available());
		packetCounts.take(paid);
		if (paid > 0 && paid < count) Alert.PARTICLES.hit(count - paid);
		return paid;
	}

	public static int packetCount(int count) {
		return Math.min(count, packetCount);
	}

	public static void endPacket() {
		inPacket = false;
	}

	// --- particles the client spawns for itself (never seen by the packet limits)

	public static boolean allowLocal() {
		if (!Config.particles || inPacket) return true;
		int rate = Config.particleLocalPerSecond;
		return localParticles.tryTake(Math.min(rate, SCREEN_CAP), rate) || hit();
	}

	public static boolean allowSpark() {
		if (!Config.particles) return true;
		int rate = Config.particleLocalPerSecond;
		return fireworkSparks.tryTake(rate, rate) || hit();
	}

	// A firework explosion loops over its sparks even when each one is skipped, so refuse the whole
	// explosion once the spark allowance is empty.
	public static boolean allowExplosion() {
		if (!Config.particles) return true;
		fireworkSparks.refill(Config.particleLocalPerSecond, Config.particleLocalPerSecond);
		return fireworkSparks.available() >= 1;
	}

	// --- lingering clouds and block "level events"

	public static int allowCloud(int count) {
		if (!Config.particles) return count;
		int granted = Math.clamp(CLOUD_BUDGET_PER_TICK - cloudParticlesThisTick, 0, Math.max(count, 0));
		cloudParticlesThisTick += granted;
		if (granted < count) Alert.PARTICLES.hit(count - granted);
		return granted;
	}

	public static boolean allowLevelEvent(int type) {
		return !Config.particles || type < SOUND_EVENT_CEILING || ++levelEventsThisTick <= Config.levelEventsPerTick || hit();
	}

	// Some level events pack a particle count into their data word. Bone meal, growth, mace and sculk
	// charge effects spend it straight through the cloud budget; the sculk charge (3006) keeps its
	// low six bits as a face mask and scales the per-face count that sits above them.
	public static int limitEventData(int type, int data) {
		if (!Config.particles) return data;
		return switch (type) {
			case 1505, 2011, 2012, 2013 -> allowCloud(data);
			case 3006 -> {
				int perFace = data >> 6;
				if (perFace <= 0) yield data;
				int total = (int) Math.min((long) perFace * CUBE_FACES, Integer.MAX_VALUE);
				int grantedPerFace = Math.max(1, allowCloud(total) / CUBE_FACES);
				yield grantedPerFace << 6 | data & 63;
			}
			default -> data;
		};
	}

	// --- geysers and guardian beams

	public static int limitGeyser(int waterBlocks) {
		return Config.particles ? Math.min(waterBlocks, GEYSER_CAP) : waterBlocks;
	}

	public static boolean beamTooLong(double distanceSqr) {
		return Config.particles && !(distanceSqr <= (double) BEAM_RANGE * BEAM_RANGE);
	}

	// --- how far they fly

	// Whether a particle may look for blocks in its way. Fast ones share a budget, the rest flies through
	// blocks like vanilla's do from 100 blocks a tick.
	public static boolean collides(double x, double y, double z) {
		if (!Config.particles) return true;
		double blocks = (Math.abs(x) + 3) * (Math.abs(y) + 3) * (Math.abs(z) + 3);
		if (blocks <= SMALL_MOVE) return true;
		if (!(blocks <= MAX_MOVE) || blocks > movesLeft) return false;
		movesLeft -= blocks;
		return true;
	}

	// --- particles that are expensive on their own: a full screen face, or one that keeps spawning more

	public static boolean allowEmitter(ParticleType<?> type) {
		if (!Config.particles) return true;
		EmitterSlots slots;
		if (type == ParticleTypes.ELDER_GUARDIAN) slots = elderGuardians;
		else if (type == ParticleTypes.EXPLOSION_EMITTER) slots = explosions;
		else if (type == ParticleTypes.GUST_EMITTER_LARGE || type == ParticleTypes.GUST_EMITTER_SMALL) slots = gusts;
		else return true;
		return slots.claim(engineTicks) || hit();
	}

	// Stands still while the game is paused or frozen, just like the particles do.
	public static void engineTick() {
		engineTicks++;
		movesLeft = MOVE_BUDGET_PER_TICK;
	}

	public static void clearEmitters() {
		elderGuardians.clear();
		explosions.clear();
		gusts.clear();
	}

	private static boolean hit() {
		Alert.PARTICLES.hit();
		return false;
	}
}
