package com.crashcushion.guard;

import com.crashcushion.ConfigChecks;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.List;

public final class GuardChecks {
	public static void main(String[] args) throws Exception {
		ConfigChecks.run();
		FrameWatchdog<String> watch = new FrameWatchdog<>();
		watch.frame("first", 0);
		assert watch.expired(1_999_999_999L, 2) == null;
		watch.frame(null, 0);
		assert watch.expired(30_000_000_000L, 2) == null;
		watch.frame("second", 30_000_000_000L);
		assert watch.expired(31_999_999_999L, 2) == null;
		assert watch.expired(32_000_000_000L, 0) == null;
		assert "second".equals(watch.expired(32_000_000_000L, 2));
		assert watch.expired(33_000_000_000L, 2) == null;
		watch.touch(33_000_000_000L);
		assert watch.expired(99_000_000_000L, 4) == null; // nothing to watch
		watch.frame("third", 100_000_000_000L);
		watch.touch(103_000_000_000L);
		assert watch.expired(106_999_999_999L, 4) == null;
		assert "third".equals(watch.expired(107_000_000_000L, 4));
		FreezeGuard.Attempts attempts = new FreezeGuard.Attempts();
		assert attempts.claim(-5) && !attempts.claim(FreezeGuard.ONCE_PER_NANOS - 6);
		assert attempts.claim(FreezeGuard.ONCE_PER_NANOS - 5) && !attempts.claim(FreezeGuard.ONCE_PER_NANOS);
		dragonDeathTiming();
		nearestFirst();
		stopOrder();
		strictBlockBudget();
		frameLimits();
		hugeCounts();
		oddShapes();
		emitterSlots();
		angles();
	}

	private static void emitterSlots() {
		EmitterSlots slots = new EmitterSlots(2, 10);
		assert slots.claim(0) && slots.claim(4) && !slots.claim(9);
		assert slots.claim(10) && !slots.claim(13) && slots.claim(14);
		slots.clear();
		assert slots.claim(15) && slots.claim(15) && !slots.claim(15);
	}

	// the same results as vanilla's loops, which add or subtract 360 until the gap is under half a turn
	private static void angles() {
		for (float last = -2000; last <= 2000; last += 62.5F) {
			for (float now = -2000; now <= 2000; now += 45) {
				float vanilla = last;
				while (now - vanilla < -180) vanilla -= 360;
				while (now - vanilla >= 180) vanilla += 360;
				assert RotationGuard.unwind(now, last) == vanilla : now + " " + last;
			}
		}
		assert RotationGuard.unwind(5, Float.NaN) == 5;
		assert Math.abs(RotationGuard.unwind(5, Float.MAX_VALUE) - 5) <= 180;
		assert RotationGuard.usable(1000, 0) == 1000 && RotationGuard.usable(Float.NaN, 370) == 10;
		assert RotationGuard.usable(Float.NaN, Float.NaN) == 0 && Math.abs(RotationGuard.usable(Float.MAX_VALUE, 0)) < 360;
	}

	private static void hugeCounts() {
		int max = Integer.MAX_VALUE;
		ParticleGuard.tick();
		assert ParticleGuard.limitEventData(1505, 15) == 15;
		assert ParticleGuard.limitEventData(2013, 750) == 750;
		assert ParticleGuard.limitEventData(2001, max) == max; // a block, not a count
		int charge = 5 << 6 | 63;
		assert ParticleGuard.limitEventData(3006, charge) == charge;
		assert ParticleGuard.limitEventData(3006, 63) == 63;
		int limited = ParticleGuard.limitEventData(3006, max);
		assert limited >> 6 > 0 && limited >> 6 <= 8192 / 6 && (limited & 63) == 63;
		ParticleGuard.tick();
		assert ParticleGuard.limitEventData(2011, max) == 8192;
		assert ParticleGuard.limitEventData(2012, max) == 0; // shared until the next tick
		assert ParticleGuard.limitEventData(3006, charge) == (1 << 6 | 63);
		ParticleGuard.tick();
		assert ParticleGuard.limitGeyser(4) == 4;
		assert ParticleGuard.limitGeyser(max) == 64;
		assert !ParticleGuard.beamTooLong(15 * 15);
		assert ParticleGuard.beamTooLong(1e9) && ParticleGuard.beamTooLong(Double.NaN);
	}

	private static void oddShapes() {
		assert !PacketGuard.tooThinForFire(0.6F, 2.9F);
		assert !PacketGuard.tooThinForFire(0, 0);
		assert PacketGuard.tooThinForFire(0, 2);
		assert PacketGuard.tooThinForFire(1, 1e30F);
		assert PacketGuard.tooThinForFire(Float.NaN, Float.NaN);
		assert !PacketGuard.badMountColumns(0) && !PacketGuard.badMountColumns(5);
		assert PacketGuard.badMountColumns(-5) && PacketGuard.badMountColumns(715_827_882);
		assert !PacketGuard.badSuggestions(suggestions(9, 9), 9);
		assert !PacketGuard.badSuggestions(suggestions(3, 9), 9);
		assert PacketGuard.badSuggestions(suggestions(500, 503), 9);
		assert PacketGuard.badSuggestions(suggestions(-20, -17), 9);
		assert PacketGuard.badSuggestions(new Suggestions(new StringRange(0, -5), List.of()), 9);
		assert PacketGuard.limitSize(3) == 3 && PacketGuard.limitSize(Float.NaN) == 0;
		assert PacketGuard.limitSize(1e30F) == 3.2e7F;
		assert !PacketGuard.badSuggestions(Suggestions.empty().join(), 0);
	}

	private static Suggestions suggestions(int start, int end) {
		StringRange range = StringRange.between(start, end);
		return new Suggestions(range, List.of(new Suggestion(range, "first")));
	}

	// AFK for ten minutes: 10 FPS on purpose
	private static void frameLimits() {
		FrameTimes afk = new FrameTimes();
		for (int i = 0; i < 100; i++) afk.add(100, 10);
		assert !afk.averageBelow(15);
		assert !afk.isSlow(100, 50);
		assert afk.isSlow(600, 500);
		for (int i = 0; i < 100; i++) afk.add(300, 10);
		assert afk.averageBelow(15);

		FrameTimes lag = new FrameTimes();
		assert lag.summary().equals("none");
		for (int i = 0; i < 100; i++) lag.add(100, 60);
		assert lag.averageBelow(15);
		assert !lag.averageBelow(0);
		assert lag.isSlow(100, 50);
		lag.add(1234, 260);
		assert lag.summary().endsWith(" 100 1234") && lag.summary().split(" ").length == 20;
		lag.pause();
		assert !lag.averageBelow(15) && lag.summary().endsWith("1234");
		lag.clear();
		assert lag.summary().equals("none");
	}

	private static void strictBlockBudget() {
		NearestBudget blocks = new NearestBudget();
		blocks.newFrame(2);
		blocks.newPass();
		assert blocks.drawStrict(90, 2);
		assert !blocks.drawStrict(2, 1);
		assert !blocks.drawStrict(1, 1);
		blocks.newFrame(2);
		blocks.newPass();
		assert !blocks.drawStrict(90, 2);
		assert blocks.drawStrict(2, 1);
		assert blocks.drawStrict(1, 1);
		assert !blocks.drawStrict(0, 1);
	}

	private static void dragonDeathTiming() {
		for (int tick = 0; tick <= 200; tick++) {
			assert DragonGuard.beforeTick(tick) == tick;
			assert DragonGuard.renderTime(tick) == tick;
		}
		for (int tick : new int[] {Integer.MIN_VALUE, -1, 201, Integer.MAX_VALUE}) {
			assert DragonGuard.beforeTick(tick) + 1 == 200;
			assert DragonGuard.renderTime(tick) == (tick < 0 ? 0 : 200);
		}
	}

	private static void nearestFirst() {
		NearestBudget budget = new NearestBudget();
		budget.newFrame(1);
		budget.newPass();
		assert budget.draw(1.9, 1);
		assert !budget.draw(1.8, 1);
		budget.newFrame(1);
		budget.newPass();
		assert !budget.draw(1.9, 1);
		assert budget.draw(1.8, 1);
		budget.newPass();
		assert budget.draw(1.8, 1);
		budget.newFrame(1);
		budget.newPass();
		assert budget.draw(100, 1);
	}

	private static void stopOrder() {
		SoundGuard.tick();
		assert !SoundGuard.blockStop(null, null);
		assert SoundGuard.blockStop(null, null);
		SoundGuard.blockPlay();
		assert !SoundGuard.blockStop(null, null);
		SoundGuard.tick();
		assert !SoundGuard.blockStop(null, null);
	}
}
