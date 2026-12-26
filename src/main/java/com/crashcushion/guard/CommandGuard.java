package com.crashcushion.guard;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.crashcushion.CrashCushion;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;

// The server describes its commands as a tree. The game walks it by calling itself, so a very deep one
// runs out of stack. Branches can also share the ones below them, and everything that is shared is gone
// through again for every branch: 40 small levels can take years.
public final class CommandGuard {
	public interface Entry {
		int crashcushion$flags();
		int crashcushion$redirect();
		int[] crashcushion$children();
	}

	private static final int HAS_REDIRECT = 8;
	private static final int MAX_DEPTH = 512; // a chat message only has room for 128 words
	private static final long MAX_BRANCHES = 1 << 20;
	private static final int MAX_STEPS = 16384; // for reading one command. A long /execute takes a few hundred
	private static final int MAX_NESTED = 512; // "at @e" is two. Vanilla crashes somewhere below 2000

	private static int steps;
	private static int nested;

	private CommandGuard() {}

	public static boolean tooComplex(List<?> entries, int root) {
		if (!Config.vanillaCrashFixes || root < 0 || root >= entries.size()) return false;
		long[] branches = new long[entries.size()];
		int[] heights = new int[entries.size()];
		boolean bad = isDeep(entries, root, new boolean[entries.size()], null, null);
		// a redirect can lead to parts that aren't below the root
		boolean[] seen = new boolean[entries.size()];
		for (int i = 0; i < seen.length && !bad; i++) {
			if (!seen[i]) bad = isDeep(entries, i, seen, branches, heights);
		}
		if (bad) Alert.PACKET.hit();
		return bad;
	}

	// Goes through the entries in the same order as the game. With branches it follows the children only
	// and adds them up, without it follows the redirects too. Being deep doesn't show from the path alone,
	// because a part that was already reached another way is skipped.
	private static boolean isDeep(List<?> entries, int start, boolean[] seen, long[] branches, int[] heights) {
		int[] path = new int[MAX_DEPTH];
		int[] step = new int[MAX_DEPTH];
		int depth = 0;
		path[0] = start;
		seen[start] = true;
		while (depth >= 0) {
			Entry entry = (Entry) entries.get(path[depth]);
			int[] children = entry.crashcushion$children();
			int at = step[depth]++;
			if (at > children.length) {
				if (branches != null) {
					long total = 1;
					int height = 0;
					for (int child : children) {
						if (child < 0 || child >= branches.length) continue;
						total += branches[child];
						height = Math.max(height, heights[child]);
					}
					if (total > MAX_BRANCHES || height >= MAX_DEPTH) return true;
					branches[path[depth]] = total;
					heights[path[depth]] = height + 1;
				}
				depth--;
				continue;
			}
			int next;
			if (at > 0) next = children[at - 1];
			else if (branches == null && (entry.crashcushion$flags() & HAS_REDIRECT) != 0) next = entry.crashcushion$redirect();
			else continue;
			if (next < 0 || next >= seen.length || seen[next]) continue; // the game reports the ones that don't exist
			if (++depth == MAX_DEPTH) return true;
			seen[next] = true;
			path[depth] = next;
			step[depth] = 0;
		}
		return false;
	}

	// The game reads every part of a command inside the one before it, so "execute at @e at @e at @e..." in a
	// command block runs out of stack. Every word can also fit several arguments, which doubles the work with
	// every word. Past a limit the rest is shown as not understood. That changes nothing about the command.
	public static void startReading() {
		if (CrashCushion.onClientThread()) steps = nested = 0;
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
}
