package com.crashcushion.guard;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import net.minecraft.core.BlockPos;
import com.crashcushion.ConfigChecks;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.List;

public final class GuardChecks {
	private static boolean matches(String pattern, String text) {
		return FilterGuard.limit(java.util.regex.Pattern.compile(pattern)).test(text);
	}

	private static void filters() throws Exception {
		// normal ones still do the same
		assert matches("stone", "textures/block/stone.png") && !matches("^stone", "textures/block/stone.png");
		assert matches("^textures/(block|item)/[a-z]{3,}\\.png$", "textures/item/apple.png");
		for (String fine : new String[]{"^textures/block/stone\\.png$", ".*", ".*foo.*", "textures/(block|item|gui)/.*\\.png", "^(?!textures/gui).*$",
			"(?i)stone", "[a-z0-9_/]+?\\.(ogg|json)", "a{2,5}[]a-c&&[^b]]{3}", "(?<name>stone|dirt)_[^/]{1,20}$", "\\Qa(|b\\E", "lang/(?:de|fr)_[a-z]{2}\\.json", "ab{0,3}c", "\\cAb",
			"textures/(" + "block_name|".repeat(300) + "x)\\.png"}) {
			java.util.regex.Pattern.compile(fine);
			assert PatternCost.tries(fine) < 20 : fine + " is " + PatternCost.tries(fine);
		}

		// these never read a letter, so nothing could stop them later
		for (String bad : new String[]{"(?:|){40}(?!)", "x(|)(|)(|)" + "(|)".repeat(40) + "$y", "((){9999}){9999}x", "(?:\\b|\\b){40}q", "(?:^|^){40}(?!)",
			"(?:a?|b?){40}(?!)", "(((){9999}){9999}){9999}", "a(?=(|){50}(?!))", "[(](|){40}$x", "(?x)#(\n(|){40}(?!)", "(|)".repeat(40) + "z", "(?:(?:|)(?:|)){25}$x",
			"(a{0}){2000000000}b", "(\\Q\\E){2000000000}b", "(a{0}|a{0}){40}b",
			"(\\x41{0}){200000000}b", "(\\u0041{0}){200000000}b", "(\\0101{0}){200000000}b", "(\\cA{0}){200000000}b", "(\\pL{0}){200000000}b",
			"(a\\Q\\E{0}){200000000}b", "(\uD83D\uDE00{0}){200000000}b", "(a{0,0}){200000000}b", "\\c[?" + "(|)".repeat(40) + "]"}) {
			java.util.regex.Pattern.compile(bad);
			assert !matches(bad, "minecraft") && PatternCost.tries(bad) > 100_000 : bad + " is " + PatternCost.tries(bad);
		}

		// 100 patterns on 50000 files is still normal
		FilterGuard.readPack(() -> {
			var normal = new java.util.ArrayList<java.util.function.Predicate<String>>();
			for (int i = 0; i < 100; i++) normal.add(FilterGuard.limit(java.util.regex.Pattern.compile("^textures/block/unused_" + i)));
			for (int i = 0; i < 50_000; i++) for (var filter : normal) filter.test("textures/block/deepslate_" + i);
			assert !FilterGuard.current().spent();
			// and so are wide ones
			var wide = FilterGuard.limit(java.util.regex.Pattern.compile(".*foo.*"));
			for (int i = 0; i < 100_000; i++) wide.test("textures/block/deepslate_" + i);
			assert !FilterGuard.current().spent();
			return null;
		});

		// allowed by the check above, but still slow. Each one only gets so much, and doesn't touch the others
		String word = "a".repeat(200) + "/";
		for (String slow : new String[]{"(a+)+$", "(a|aa)+b", "(|){12}q", "x" + "()".repeat(5000)}) {
			var other = FilterGuard.readPack(() -> FilterGuard.limit(java.util.regex.Pattern.compile("stone")));
			long start = System.nanoTime();
			var work = FilterGuard.readPack(() -> {
				var filter = FilterGuard.limit(java.util.regex.Pattern.compile(slow));
				for (int i = 0; i < 3_000_000 && !FilterGuard.current().spent(); i++) filter.test(word);
				return FilterGuard.current();
			});
			long ms = (System.nanoTime() - start) / 1_000_000;
			System.out.println("Slow pattern " + slow.substring(0, Math.min(20, slow.length())) + " took " + ms + " ms");
			assert ms < 20_000;
			assert work.spent();
			assert other.test("stone");
			FilterGuard.reload();
		}

		assert PackLimits.info(new java.io.ByteArrayInputStream(new byte[1000])).readAllBytes().length == 1000;
		boolean stopped = false;
		try {
			PackLimits.info(new java.io.ByteArrayInputStream(new byte[3 << 20])).readAllBytes();
		} catch (java.io.IOException e) {
			stopped = true;
		}
		assert stopped;
	}

	public static void main(String[] args) throws Exception {
		ConfigChecks.run();
		LifecycleChecks.run();
		com.crashcushion.SwarmTwoCheck.run();
		filters();
		SwarmOneCheck.run();
		var poll = new StackTraceElement("org.lwjgl.sdl.SDLEvents", "nSDL_PollEvent", null, -2);
		var events = new StackTraceElement("com.mojang.blaze3d.platform.SDLEventHandler", "pollEvents", null, 1);
		var key = new StackTraceElement("net.minecraft.client.KeyboardHandler", "keyPress", null, 1);
		assert ConnectionGuard.waitsForWindow(new StackTraceElement[]{poll, events});
		assert !ConnectionGuard.waitsForWindow(new StackTraceElement[]{key, events}) && !ConnectionGuard.waitsForWindow(new StackTraceElement[]{key, poll, events});
		var iris = new StackTraceElement("net.irisshaders.iris.pipeline.PipelineManager", "preparePipeline", null, 1);
		var shadows = new StackTraceElement("net.irisshaders.iris.shadows.ShadowRenderer", "renderShadows", null, 1);
		assert ConnectionGuard.compilesShaders(new StackTraceElement[]{poll, iris, key}) && !ConnectionGuard.compilesShaders(new StackTraceElement[]{key, shadows});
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
		// a PC that slept for a minute isn't a frozen game, but the usual checks and a short hiccup count
		assert !ConnectionGuard.paused(0, 60_000_000_000L) && !ConnectionGuard.paused(1, 100_000_000L) && !ConnectionGuard.paused(1, 3_000_000_000L);
		// after a frame of 2.5 seconds it can't blame what was drawn before, and a normal look isn't late
		assert !ConnectionGuard.late(0, 60_000_000_000L) && !ConnectionGuard.late(1, 100_000_000L) && ConnectionGuard.late(1, 2_500_000_000L);
		BlockEntityGuard.newPass();
		for (int i = 0; i < 8; i++) assert BlockEntityGuard.lookForAir(Config.structureMaxShowAirVolume) : i;
		assert !BlockEntityGuard.lookForAir(Config.structureMaxShowAirVolume) && !BlockEntityGuard.lookForAir(1);
		BlockEntityGuard.newPass();
		assert BlockEntityGuard.lookForAir(1) && !BlockEntityGuard.lookForAir(Config.structureMaxShowAirVolume + 1L);
		var waits = new ConnectionGuard.Waits();
		for (int i = 0; i < 20; i++) assert !waits.look(i % 5 == 0 ? Thread.State.RUNNABLE : Thread.State.WAITING) : i;
		assert waits.look(Thread.State.TIMED_WAITING) && waits.look(Thread.State.RUNNABLE) && !waits.look(Thread.State.RUNNABLE);
		waiting();
		FreezeGuard.Attempts attempts = new FreezeGuard.Attempts();
		assert attempts.claim(-5) && !attempts.claim(FreezeGuard.ONCE_PER_NANOS - 6);
		assert attempts.claim(FreezeGuard.ONCE_PER_NANOS - 5) && !attempts.claim(FreezeGuard.ONCE_PER_NANOS);
		// asking doesn't use it up, but the same thing is only asked once and leaving always wins
		assert attempts.free(FreezeGuard.ONCE_PER_NANOS * 3) && attempts.claim(FreezeGuard.ONCE_PER_NANOS * 3);
		assert FreezeGuard.recoverGame() && !FreezeGuard.recoverGame();
		FreezeGuard.leave(FreezeGuard.frame());
		assert !FreezeGuard.recoverGame();
		dialogCosts();
		dragonDeathTiming();
		nearestFirst();
		shadows();
		nearestPlayers();
		stopOrder();
		strictBlockBudget();
		hiddenBlocks();
		frameLimits();
		hugeCounts();
		fastParticles();
		oddShapes();
		emitterSlots();
		angles();
	}

	private static boolean dialogFits(String part, int times) {
		var json = "{\"body\":[" + (part + ",").repeat(times - 1) + part + "]}";
		return new DialogGuard.Cost().fits(com.google.gson.JsonParser.parseString(json), false, 0);
	}

	private static void dialogCosts() {
		// player heads with a signed skin and buttons with a long command are normal
		String head = "{\"type\":\"item\",\"item\":{\"id\":\"player_head\",\"components\":{\"profile\":\"" + "x".repeat(1200) + "\"}}}";
		assert dialogFits(head, 100) && !dialogFits(head, 5000);
		assert dialogFits("{\"label\":\"a\",\"action\":{\"type\":\"run_command\",\"command\":\"" + "x".repeat(500) + "\"}}", 100);
		assert dialogFits("{\"translate\":\"block.minecraft.stone\"}", 400);
		// a menu with a gradient has a component for every letter
		String letter = "{\"text\":\"a\",\"color\":\"#12ab9f\",\"bold\":true,\"italic\":false}";
		assert dialogFits(letter, 4000) && !dialogFits(letter, 6000);
		assert !dialogFits("{\"label\":\"a\",\"action\":{}}", 2000);
		// what you can see still counts
		assert !dialogFits("{\"contents\":\"" + "x".repeat(1200) + "\"}", 100);
		assert !dialogFits("{\"text\":\"" + "x".repeat(200) + "\",\"obfuscated\":true}", 10);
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

	private static void fastParticles() {
		ParticleGuard.engineTick();
		assert !ParticleGuard.collides(57, 57, 57) && !ParticleGuard.collides(99, 9, 9);
		assert ParticleGuard.collides(0, -99, 0) && ParticleGuard.collides(10, -10, 10); // straight down is cheap
		int fast = 0;
		while (fast < 100_000 && ParticleGuard.collides(-13, 13, 13)) fast++;
		assert fast > 50 && fast < 65 : fast;
		assert ParticleGuard.collides(2, -2, 2) && ParticleGuard.collides(0, 0, 0); // normal ones always do
		ParticleGuard.engineTick();
		assert ParticleGuard.collides(-13, 13, 13);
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
		assert FrameTimes.fps(500).equals("2") && FrameTimes.fps(600).equals("1.7") && FrameTimes.fps(50).equals("20") && FrameTimes.fps(1500).equals("0.7");
	}

	private static void hiddenBlocks() {
		var blocks = new NearbyBlocks();
		var pos = new BlockPos(-1, -64, 16);
		blocks.refuse(pos, -64);
		blocks.refuse(pos, -64);
		blocks.refuse(pos.above(), -64);
		blocks.refuse(pos.east(), -64);
		assert blocks.hidden() == 3;
		blocks.forget(pos);
		assert blocks.hidden() == 2;
		blocks.unload(-1, 1);
		assert blocks.hidden() == 1;
		blocks.clear();
		assert blocks.hidden() == 0;

		var render = Alert.BLOCK_ENTITIES;
		var signs = Alert.SIGN_TEXT;
		long before = render.count(), texts = signs.count();
		DrawPass.setMain(false);
		render.skipped();
		signs.skipped();
		DrawPass.setMain(true);
		render.skipped();
		render.skipped();
		signs.skipped();
		DrawPass.setMain(false);
		render.skipped();
		signs.skipped();
		DrawPass.setMain(true);
		assert render.count() == before && signs.count() == texts;
		BlockEntityGuard.newFrame();
		assert render.count() == before + 2 && signs.count() == texts + 1;
		assert Alert.recent(5000).contains("block_entities 2") && Alert.recent(5000).contains("sign_text 1");
		render.skipped();
		assert Alert.recent(5000).contains("block_entities 2");
		BlockEntityGuard.newFrame();
		assert Alert.recent(5000).contains("block_entities 1") && !Alert.recent(5000).contains("sign_text");
		BlockEntityGuard.newFrame();
		assert !Alert.recent(5000).contains("block_entities");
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

	// they get the same again, but the main view must not lose anything
	// how long a freeze lasts until it disconnects, in tenths of a second. It waits, and works every so often
	private static int frozen(int workEvery, int workFor) {
		FrameWatchdog<String> watch = new FrameWatchdog<>();
		var waits = new ConnectionGuard.Waits();
		watch.frame("server", 5);
		for (int i = 1; i < 2000; i++) {
			long now = 5 + i * 100_000_000L;
			boolean works = i % workEvery < workFor;
			if (waits.look(works ? Thread.State.RUNNABLE : Thread.State.WAITING)) watch.waits(now, ConnectionGuard.limit(false));
			if (watch.expired(now, ConnectionGuard.limit(false)) != null) return i;
		}
		return -1;
	}

	private static void waiting() {
		int normal = Config.freezeWatchdogSeconds, joining = Config.joiningFreezeSeconds;
		assert frozen(10_000, 0) == 300 : frozen(10_000, 0); // only waits
		assert frozen(20, 10) == 300 : frozen(20, 10); // both, over and over
		assert frozen(1, 1) == 40 : frozen(1, 1); // only works
		Config.joiningFreezeSeconds = 0;
		assert frozen(10_000, 0) == 300 && frozen(20, 10) == 300 && frozen(1, 1) == 40;
		Config.freezeWatchdogSeconds = 0;
		Config.joiningFreezeSeconds = joining;
		assert frozen(10_000, 0) == -1 && frozen(20, 10) == -1 && frozen(1, 1) == -1;
		Config.freezeWatchdogSeconds = 60;
		assert frozen(10_000, 0) == 600 && frozen(20, 10) == 600;
		Config.freezeWatchdogSeconds = normal;
		// a frame starts over
		FrameWatchdog<String> watch = new FrameWatchdog<>();
		watch.frame("server", 0);
		assert watch.waits(29_000_000_000L, 4) && !watch.waits(31_000_000_000L, 4);
		watch.frame("server", 31_000_000_000L);
		assert watch.waits(60_000_000_000L, 4) && watch.expired(60_500_000_000L, 4) == null;
	}

	private static void shadows() {
		NearestBudget budget = new NearestBudget();
		for (int frame = 0; frame < 3; frame++) {
			budget.newFrame(80);
			budget.newPass();
			for (int i = 0; i < 80; i++) assert budget.drawStrict(i, 1) : frame + " " + i;
			DrawPass.setMain(false);
			for (int i = 0; i < 80; i++) assert budget.drawStrict(i, 1) : frame + " shadow " + i;
			assert !budget.drawStrict(0, 1);
			DrawPass.setMain(true);
		}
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

	// one each, and never more than the limit
	private static void nearestPlayers() {
		NearestBudget players = new NearestBudget();
		int[] distances = {90, 10, 80, 20, 70, 30, 60, 40, 50};
		for (int frame = 0; frame < 3; frame++) {
			players.newFrame(3);
			players.newPass();
			int drawn = 0;
			for (int distance : distances) {
				if (!players.drawStrict(distance, 1)) continue;
				drawn++;
				assert frame == 0 || distance <= 30 : distance;
			}
			assert drawn == 3 : drawn;
		}
		players.newFrame(0);
		players.newPass();
		assert !players.drawStrict(1, 1);
	}

	private static void stopOrder() {
		SoundGuard.tick();
		assert !SoundGuard.blockStop(null, null);
		long alerts = com.crashcushion.Alert.STOP_SOUND.count();
		for (int i = 0; i < 1000; i++) assert SoundGuard.blockStop(null, null);
		assert com.crashcushion.Alert.STOP_SOUND.count() == alerts : "an alert for nothing";
		SoundGuard.blockPlay();
		assert !SoundGuard.blockStop(null, null);
		SoundGuard.tick();
		assert !SoundGuard.blockStop(null, null);
	}
}
