package com.crashcushion.guard;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.crashcushion.TokenBucket;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

// Preserve stop/play order for music maps like Eidolon by Thorioum.
// https://github.com/Thorioum/eidolon
public final class SoundGuard {
	private record Stop(@Nullable Identifier name, @Nullable SoundSource source) {}

	private static final Stop ALL = new Stop(null, null);

	private static final Set<Stop> DONE = new HashSet<>();
	private static int stopsThisTick;

	// Only about 250 play at once, but each start takes a while: a room full of lava turning to stone is 32768.
	private static final int MAX_STARTS_PER_TICK = 1000;
	private static int startsThisTick;

	// A pack can mix short and long variants in the same event. Match vanilla's
	// seeded choice on the client thread without advancing its random source.
	private static final class Variant {
		static final RandomSource RANDOM = RandomSource.create(0);
	}

	private static final Map<Identifier, Integer> STARTED_THIS_TICK = new HashMap<>();
	private static final TokenBucket STARTS = new TokenBucket();

	private SoundGuard() {}

	public static void tick() {
		DONE.clear();
		stopsThisTick = 0;
		startsThisTick = 0;
		STARTED_THIS_TICK.clear();
	}

	// any sound starting makes earlier stops meaningful again
	public static boolean blockPlay() {
		if (Config.soundSpamFix && ++startsThisTick > MAX_STARTS_PER_TICK) {
			Alert.SOUND.hit();
			return true;
		}
		DONE.clear();
		return false;
	}

	// sounds can change with the resource packs
	public static void onReload() {
		tick();
		STARTS.reset();
	}

	public static boolean blockStop(@Nullable Identifier name, @Nullable SoundSource source) {
		if (!Config.stopSoundFix) return false;
		Stop stop = new Stop(name, source);
		if (DONE.contains(ALL) || DONE.contains(stop)) return true; // it wouldn't do anything
		if (stopsThisTick >= Config.stopSoundMaxPerTick) {
			Alert.STOP_SOUND.hit();
			return true;
		}
		DONE.add(stop);
		stopsThisTick++;
		return false;
	}

	// Volume also affects distance. Leave all finite values to vanilla.
	public static boolean invalid(float volume, float pitch) {
		if (!Config.vanillaCrashFixes || (Float.isFinite(volume) && Float.isFinite(pitch))) return false;
		Alert.SOUND.hit();
		return true;
	}

	public static boolean blockStart(Holder<SoundEvent> sound, long seed) {
		if (!Config.soundSpamFix) return false;
		Identifier id = sound.value().location();
		WeighedSoundEvents events = Minecraft.getInstance().getSoundManager().getSoundEvent(id);
		if (events == null) return false;
		Variant.RANDOM.setSeed(seed);
		Sound picked = events.getSound(Variant.RANDOM);
		if (picked == null || !picked.shouldStream()) return false;

		int perSecond = Config.soundMaxStreamingPerSecond;
		if (STARTED_THIS_TICK.merge(id, 1, Integer::sum) <= Config.soundMaxSamePerTick && STARTS.tryTake(perSecond, perSecond)) return false;
		Alert.SOUND.hit();
		return true;
	}
}
