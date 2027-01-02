package com.crashcushion.guard.sound;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.TokenBucket;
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

// Sounds have to stop and start in the same order as the server said, for music maps like Eidolon by Thorioum.
// https://github.com/Thorioum/eidolon
public final class SoundGuard {
	private record Stop(@Nullable Identifier name, @Nullable SoundSource source) {}

	private static final Stop ALL = new Stop(null, null);

	private static final Set<Stop> DONE = new HashSet<>();
	// Only about 250 play at once, but each start takes a while: a room full of lava turning to stone is 32768.
	private static final int MAX_STARTS_PER_TICK = 1000;
	private static final Map<Identifier, Integer> STARTED_THIS_TICK = new HashMap<>();
	private static final TokenBucket STARTS = new TokenBucket();
	private static int startsThisTick;
	private static int stopsThisTick;

	// One sound event can have short and long files. This picks the same one as the game, without using up its random numbers.
	private static final class Variant {
		static final RandomSource RANDOM = RandomSource.create(0);
	}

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
			Alert.SOUND.hit(Why.SAME_TICK);
			return true;
		}
		DONE.clear();
		return false;
	}

	// sounds can change with the resource packs
	public static void reset() {
		tick();
		STARTS.reset();
	}

	public static boolean blockStop(@Nullable Identifier name, @Nullable SoundSource source) {
		if (!Config.stopSoundFix) return false;
		Stop stop = new Stop(name, source);
		if (DONE.contains(ALL) || DONE.contains(stop)) return true; // it wouldn't do anything
		if (stopsThisTick >= Config.stopSoundMaxPerTick) {
			Alert.STOP_SOUND.hit(Why.STOP_SOUNDS);
			return true;
		}
		DONE.add(stop);
		stopsThisTick++;
		return false;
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
		boolean same = STARTED_THIS_TICK.merge(id, 1, Integer::sum) > Config.soundMaxSamePerTick;
		if (!same && STARTS.tryTake(perSecond, perSecond)) return false;
		Alert.SOUND.hit(same ? Why.SAME_SOUND : Why.LONG_SOUNDS);
		return true;
	}
}
