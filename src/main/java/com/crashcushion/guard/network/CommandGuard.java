package com.crashcushion.guard.network;

import com.crashcushion.CrashCushion;
import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.CountedText;
import com.crashcushion.guard.PatternCost;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;

// The server describes its commands as a tree. The game walks it by calling itself, so a very deep one
// runs out of stack. Branches can also share the ones below them, and everything that is shared is gone
// through again for every branch: 40 small levels can take years.
public final class CommandGuard {
	private static final int HAS_REDIRECT = 8;
	private static final int MAX_DEPTH = 512; // a chat message only has room for 128 words
	private static final long MAX_BRANCHES = 1 << 20;
	private static final int MAX_STEPS = 16384; // for reading one command. A long /execute takes a few hundred
	private static final int MAX_NESTED = 512; // "at @e" is two. Vanilla crashes somewhere below 2000
	private static final long MAX_PATTERN_WORK = 2_000_000; // a few milliseconds for one command

	private static int steps;
	private static int nested;
	private static long patternWork = MAX_PATTERN_WORK;

	public interface Entry {
		int crashcushion$flags();
		int crashcushion$redirect();
		int[] crashcushion$children();
	}

	private CommandGuard() {}

	public static boolean tooComplex(List<?> entries, int root) {
		if (!Config.vanillaCrashFixes || root < 0 || root >= entries.size()) return false;
		boolean bad = tooDeep(entries, root, new boolean[entries.size()], 0);
		// a redirect can lead to parts that aren't below the root
		Size[] known = new Size[entries.size()];
		for (int i = 0; i < known.length && !bad; i++) {
			if (known[i] == null) bad = tooBig(entries, i, known, 0);
		}
		if (bad) Alert.PACKET.hit(Why.COMMANDS);
		return bad;
	}

	// Goes through the entries in the same order as the game, which skips the ones it has seen.
	private static boolean tooDeep(List<?> entries, int at, boolean[] seen, int depth) {
		if (at < 0 || at >= seen.length || seen[at]) return false; // the game reports the ones that don't exist
		if (depth == MAX_DEPTH) return true;
		Entry entry = (Entry) entries.get(at);
		if ((entry.crashcushion$flags() & HAS_REDIRECT) != 0 && tooDeep(entries, entry.crashcushion$redirect(), seen, depth + 1)) return true;
		seen[at] = true;
		for (int child : entry.crashcushion$children()) {
			if (tooDeep(entries, child, seen, depth + 1)) return true;
		}
		return false;
	}

	// what's below an entry, with itself. Shared parts count again for every branch
	private record Size(long branches, int height) {}

	// Only the children, a redirect isn't gone through again. Measures each entry once.
	private static boolean tooBig(List<?> entries, int at, Size[] known, int depth) {
		if (depth == MAX_DEPTH) return true;
		known[at] = new Size(0, 0); // in case it leads back here
		long branches = 1;
		int height = 1;
		for (int child : ((Entry) entries.get(at)).crashcushion$children()) {
			if (child < 0 || child >= known.length) continue;
			if (known[child] == null && tooBig(entries, child, known, depth + 1)) return true;
			branches += known[child].branches;
			height = Math.max(height, known[child].height + 1);
		}
		known[at] = new Size(branches, height);
		return branches > MAX_BRANCHES || height > MAX_DEPTH;
	}

	// The game reads every part of a command inside the one before it, so "execute at @e at @e at @e..." in a
	// command block runs out of stack. Every word can also fit several arguments, which doubles the work with
	// every word. Past a limit the rest is shown as not understood. That changes nothing about the command.
	public static void startReading() {
		if (CrashCushion.onClientThread()) {
			steps = nested = 0;
			patternWork = MAX_PATTERN_WORK;
		}
	}

	public static boolean stopReading() {
		if (!CrashCushion.onClientThread()) return false;
		if (Config.vanillaCrashFixes && (nested >= MAX_NESTED || steps >= MAX_STEPS)) return true;
		steps++;
		nested++;
		return false;
	}

	public static void doneReading() {
		if (CrashCushion.onClientThread()) nested--;
	}

	// a tag with thousands of lists inside each other
	public static CommandSyntaxException tooDeep(StackOverflowError e) {
		if (!Config.vanillaCrashFixes || !CrashCushion.onClientThread()) throw e;
		return CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownArgument().create();
	}

	// one that takes too long doesn't fit what you typed
	public static boolean matches(Matcher matcher, String text, BooleanSupplier original) {
		if (!Config.vanillaCrashFixes || !CrashCushion.onClientThread()) return original.getAsBoolean();
		int start = matcher.regionStart(), end = matcher.regionEnd();
		String pattern = matcher.pattern().pattern();
		patternWork -= pattern.length();
		if (patternWork <= 0) return false;
		long tries = Math.max(1, PatternCost.tries(pattern));
		if (tries > patternWork) return false;
		var counted = new CountedText(text, patternWork / tries);
		matcher.reset(counted).region(start, end);
		try {
			return original.getAsBoolean();
		} catch (CountedText.TooMuch | StackOverflowError e) {
			return false;
		} finally {
			patternWork -= counted.reads() * tries;
		}
	}
}
