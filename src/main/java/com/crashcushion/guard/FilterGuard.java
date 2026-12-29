package com.crashcushion.guard;

import com.crashcushion.Config;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// A resource pack can hide files of the packs below it with a list of patterns. The list has no limit, and every
// pattern is tried for every file. 400000 of them fit in a 1 MB pack, and loading that takes hours.
// Packs load on many threads.
public final class FilterGuard {
	private static final Logger LOGGER = LoggerFactory.getLogger("crashcushion");
	private static final long PACK_WORK = 500_000_000L; // up to 8 seconds on one core, but packs load on many
	private static final long TOTAL_WORK = 3 * PACK_WORK;
	private static final long MAX_TRIES = 100_000;
	private static final int NORMAL_TRIES = 20;
	private static final int TEST_COST = 16;
	private static final long FORGET_NANOS = 60_000_000_000L;

	// How much the patterns of one pack did so far. One bad pack shouldn't turn off the filters of the others.
	public static final class Work {
		private final long max;
		private final Work all;
		private final AtomicLong done = new AtomicLong();
		private volatile long started = System.nanoTime();
		private volatile boolean spent;

		private Work(long max, Work all) {
			this.max = max;
			this.all = all;
		}

		// The rest of the list doesn't have to be looked at anymore.
		public boolean spent() {
			return Config.vanillaCrashFixes && (spent || all != null && all.spent);
		}

		// what's left, or less than 0
		private long add(long work) {
			long left = max - done.addAndGet(work);
			// The game looks for files while you play too. That slowly adds up, but is no problem.
			if (left < 0 && !spent && System.nanoTime() - started > FORGET_NANOS) {
				started = System.nanoTime();
				done.set(work);
				left = max - work;
			}
			return all == null ? left : Math.min(left, all.add(work));
		}

		private boolean stop(Pattern pattern) {
			if (!spent) {
				String text = pattern.pattern();
				LOGGER.warn("A resource pack hides files with patterns that take too long, ignoring them until the next reload. Last one: {}",
					text.length() > 100 ? text.substring(0, 100) + "..." : text);
			}
			spent = true;
			if (all != null && all.done.get() > all.max) all.spent = true;
			return false;
		}
	}

	private static volatile Work total = new Work(TOTAL_WORK, null);
	private static volatile Work textures = new Work(PACK_WORK, total); // the ones in atlas files
	private static final ThreadLocal<Work> READING = new ThreadLocal<>();

	private FilterGuard() {}

	// resource packs are being loaded again
	public static void reload() {
		total = new Work(TOTAL_WORK, null);
		textures = new Work(PACK_WORK, total);
	}

	// Patterns that are read in here belong to one pack.
	public static <T> T readPack(Supplier<T> read) {
		READING.set(new Work(PACK_WORK, total));
		try {
			return read.get();
		} finally {
			READING.remove();
		}
	}

	public static Work current() {
		Work work = READING.get();
		return work == null ? textures : work;
	}

	public static Predicate<String> limit(Pattern pattern) {
		Work work = current();
		long tries = PatternCost.tries(pattern.pattern());
		if (tries > MAX_TRIES && Config.vanillaCrashFixes) {
			LOGGER.warn("Ignoring a pattern of a resource pack, it could take forever");
		}
		return text -> {
			if (!Config.vanillaCrashFixes) return pattern.matcher(text).find();
			return tries <= MAX_TRIES && !work.spent() && test(pattern, text, tries, work);
		};
	}

	private static boolean test(Pattern pattern, String text, long tries, Work work) {
		long perLetter = tries > NORMAL_TRIES ? tries : 1;
		long left = work.add(TEST_COST + pattern.pattern().length() + (tries > NORMAL_TRIES ? tries * (text.length() + 1) : 0));
		if (left < 0) return work.stop(pattern);
		Counted counted = new Counted(text, left / perLetter);
		try {
			return pattern.matcher(counted).find();
		} catch (TooMuch | StackOverflowError e) {
			return work.stop(pattern);
		} finally {
			work.add(counted.reads * perLetter);
		}
	}

	// One bad pattern can go back and forth over the same text forever, and this is the only way to stop it.
	private static final class Counted implements CharSequence {
		private final String text;
		private final long max;
		private long reads;

		Counted(String text, long max) {
			this.text = text;
			this.max = max;
		}

		@Override
		public char charAt(int index) {
			if (++reads > max) throw new TooMuch();
			return text.charAt(index);
		}

		@Override
		public int length() {
			return text.length();
		}

		@Override
		public CharSequence subSequence(int start, int end) {
			return text.substring(start, end);
		}

		@Override
		public String toString() {
			return text;
		}
	}

	private static final class TooMuch extends RuntimeException {
		TooMuch() {
			super(null, null, false, false);
		}
	}
}
