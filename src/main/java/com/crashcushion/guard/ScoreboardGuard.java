package com.crashcushion.guard;

import com.crashcushion.Config;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Collection;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.Scoreboard;

// The sidebar rebuilds a PlayerScoreEntry for every tracked score and sorts the lot every frame,
// even though only 15 are shown. A huge objective (a command block creation gone wrong, or spam)
// drops the client to single digit FPS, and more entries freeze it. The list only changes when a
// score does, so the result is cached and rebuilt only after a client-side score change. Showing
// the top 15 is unaffected: the Hud still filters, sorts and limits the cached list the same way.
public final class ScoreboardGuard {
	// Only the client thread reads or writes these: score packets and the sidebar both run there.
	private static long version;
	private static long cachedVersion = -1;
	private static Objective cachedObjective;
	private static Collection<PlayerScoreEntry> cached;
	private static long rebuilds;

	private ScoreboardGuard() {}

	// a client-side score was added, changed or reset
	public static void changed() {
		version++;
	}

	public static Collection<PlayerScoreEntry> sidebarScores(Scoreboard scoreboard, Objective objective, Operation<Collection<PlayerScoreEntry>> original) {
		if (!Config.nameLimits) return original.call(scoreboard, objective);
		if (objective == cachedObjective && cachedVersion == version && cached != null) return cached;
		cached = original.call(scoreboard, objective);
		cachedObjective = objective;
		cachedVersion = version;
		rebuilds++;
		return cached;
	}

	// how many times the sidebar has actually been rebuilt, for the regression test
	public static long rebuilds() {
		return rebuilds;
	}
}
