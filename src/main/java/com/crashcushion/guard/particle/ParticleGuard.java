package com.crashcushion.guard.particle;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.TokenBucket;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;

// Limits for particles, from the server and from the game itself.
public final class ParticleGuard {
	private static final int SCREEN_CAP = 16384; // the game never shows more at once
	private static final int SOUND_EVENT_CEILING = 1500; // level events below this are only sounds
	private static final int CLOUD_BUDGET_PER_TICK = 8192;
	private static final int GEYSER_CAP = 64;
	private static final int BEAM_RANGE = 256;
	private static final int CUBE_FACES = 6;
	private static final int SMALL_MOVE = 125; // blocks looked at when going 2 blocks a tick in every direction
	private static final int MAX_MOVE = 4096;
	private static final int MOVE_BUDGET_PER_TICK = 262144;

	private static final TokenBucket INCOMING = new TokenBucket();
	private static final TokenBucket IN_PACKETS = new TokenBucket();
	private static final TokenBucket LOCAL = new TokenBucket();
	private static final TokenBucket SPARKS = new TokenBucket();

	private static int cloudParticlesThisTick;
	private static int levelEventsThisTick;
	private static int localThisTick;

	private static final EmitterSlots ELDER_GUARDIANS = new EmitterSlots(1, 31);
	private static final EmitterSlots EXPLOSIONS = new EmitterSlots(256, 9); // about 12000 particles
	private static final EmitterSlots GUSTS = new EmitterSlots(16, 9);
	private static long engineTicks;
	private static double movesLeft = MOVE_BUDGET_PER_TICK;

	// beginPacket already counted the particles of this packet, so allowLocal shouldn't.
	private static boolean inPacket;
	private static int packetCount = Integer.MAX_VALUE;
	private static final int TOTEMS_PER_TICK = 16;
	private static int totemsThisTick;

	private ParticleGuard() {}

	public static synchronized void reset() {
		INCOMING.reset();
		IN_PACKETS.reset();
		LOCAL.reset();
		SPARKS.reset();
		movesLeft = MOVE_BUDGET_PER_TICK;
		clearEmitters();
		tick();
	}

	public static void tick() {
		cloudParticlesThisTick = 0;
		levelEventsThisTick = 0;
		localThisTick = 0;
		totemsThisTick = 0;
	}

	// Only counts packets, on the network thread. beginPacket counts the particles in them.
	public static synchronized boolean allowIncoming() {
		if (!Config.particles) return true;
		int rate = Config.particlePacketsPerSecond;
		return INCOMING.tryTake(rate, rate) || hit(Why.EFFECTS);
	}

	// Pays for the particles of one packet. False if it should be skipped.
	public static boolean beginPacket(int count) {
		packetCount = Integer.MAX_VALUE;
		if (Config.particles) {
			// a count of 0 means one particle with an exact motion
			packetCount = count < 0 ? 0 : spend(count == 0 ? 1 : count);
			if (packetCount == 0) return hit(Why.SERVER_PARTICLES);
		}
		inPacket = true;
		return true;
	}

	private static int spend(int count) {
		IN_PACKETS.refill(Config.particleMaxPerWindow, Config.particleMaxPerWindow);
		int paid = (int) Math.min(Math.min(count, Config.particleMaxPerPacket), IN_PACKETS.available());
		IN_PACKETS.take(paid);
		if (paid > 0 && paid < count) {
			Alert.PARTICLES.hit(paid == Config.particleMaxPerPacket ? Why.ONE_EFFECT : Why.SERVER_PARTICLES, count - paid);
		}
		return paid;
	}

	public static int packetCount(int count) {
		return Math.min(count, packetCount);
	}

	public static void endPacket() {
		inPacket = false;
	}

	// particles the game makes by itself
	public static boolean allowLocal() {
		if (!Config.particles || inPacket) return true;
		int rate = Config.particleLocalPerSecond;
		if (LOCAL.tryTake(Math.min(rate, SCREEN_CAP), rate)) {
			localThisTick++;
			return true;
		}
		// a higher setting doesn't help against that many at once
		return hit(rate > SCREEN_CAP && localThisTick > SCREEN_CAP / 2 ? Why.SAME_TICK : Why.OWN_PARTICLES);
	}

	public static boolean allowSpark() {
		if (!Config.particles) return true;
		int rate = Config.particleLocalPerSecond;
		return SPARKS.tryTake(rate, rate) || hit(Why.OWN_PARTICLES);
	}

	// A firework goes through all of its sparks even if none are allowed, so skip the whole explosion then.
	public static boolean allowExplosion() {
		if (!Config.particles) return true;
		SPARKS.refill(Config.particleLocalPerSecond, Config.particleLocalPerSecond);
		return SPARKS.available() >= 1;
	}

	public static int allowCloud(int count) {
		if (!Config.particles) return count;
		int granted = Math.clamp(CLOUD_BUDGET_PER_TICK - cloudParticlesThisTick, 0, Math.max(count, 0));
		cloudParticlesThisTick += granted;
		if (granted < count) Alert.PARTICLES.hit(Why.SAME_TICK, count - granted);
		return granted;
	}

	public static boolean allowLevelEvent(int type) {
		return !Config.particles || type < SOUND_EVENT_CEILING || ++levelEventsThisTick <= Config.levelEventsPerTick
			|| hit(Why.BLOCK_EFFECTS);
	}

	// For some level events the data is how many particles they make. Sculk charge (3006) has the sides of the
	// block in the lowest 6 bits, and how many for each side above that.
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

	public static int limitGeyser(int waterBlocks) {
		return Config.particles ? Math.min(waterBlocks, GEYSER_CAP) : waterBlocks;
	}

	public static boolean beamTooLong(double distanceSqr) {
		return Config.particles && !(distanceSqr <= (double) BEAM_RANGE * BEAM_RANGE);
	}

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

	// A few particles are slow by themselves: they fill the screen or keep making others.
	public static boolean allowEmitter(ParticleType<?> type) {
		if (!Config.particles) return true;
		EmitterSlots slots;
		if (type == ParticleTypes.ELDER_GUARDIAN) slots = ELDER_GUARDIANS;
		else if (type == ParticleTypes.EXPLOSION_EMITTER) slots = EXPLOSIONS;
		else if (type == ParticleTypes.GUST_EMITTER_LARGE || type == ParticleTypes.GUST_EMITTER_SMALL) slots = GUSTS;
		else return true;
		return slots.claim(engineTicks) || hit(Why.BIG_EFFECTS);
	}

	// Stands still while the game is paused or frozen, just like the particles do.
	public static void engineTick() {
		engineTicks++;
		movesLeft = MOVE_BUDGET_PER_TICK;
	}

	public static void clearEmitters() {
		ELDER_GUARDIANS.clear();
		EXPLOSIONS.clear();
		GUSTS.clear();
	}

	private static boolean hit(Why why) {
		Alert.PARTICLES.hit(why);
		return false;
	}

	public static boolean blockTotem() {
		if (!Config.particles || ++totemsThisTick <= TOTEMS_PER_TICK) return false;
		Alert.TOTEM.hit(Why.SAME_TICK);
		return true;
	}
}
