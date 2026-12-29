package com.crashcushion.guard;

import com.crashcushion.Config;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.scores.PlayerScoreEntry;
import org.jspecify.annotations.Nullable;

// The game goes through every score and every listed player each frame, to show 15 of them in the sidebar and 80
// while you hold Tab. Tens of thousands take it down to a few FPS, so the list is kept until something in it changes.
// Client thread only.
public final class CachedList<T> {
	public static final CachedList<Collection<PlayerScoreEntry>> SIDEBAR = new CachedList<>();
	public static final CachedList<List<PlayerInfo>> TAB_LIST = new CachedList<>();

	private static final long MAX_NANOS = 1_000_000_000L; // in case something changed it without us noticing
	// A list that's slow to make lasts longer, so this never costs over 1%, or 10% if it keeps changing.
	private static final int REST = 100;

	private @Nullable T list;
	private @Nullable Object owner;
	private long made;
	private long took;
	private boolean stale;
	private long rebuilds;

	private CachedList() {}

	public static void clear() {
		SIDEBAR.list = null;
		SIDEBAR.owner = null;
		TAB_LIST.list = null;
	}

	public void changed() {
		stale = true;
	}

	public T get(@Nullable Object of, Supplier<T> make) {
		if (!Config.nameLimits) return make.get();
		T kept = list;
		long started = System.nanoTime();
		long lasts = stale ? took * 10 : Math.max(MAX_NANOS, took * REST);
		if (kept != null && of == owner && started - made <= lasts) return kept;
		stale = false;
		kept = make.get();
		list = kept;
		owner = of;
		made = System.nanoTime();
		took = made - started;
		rebuilds++;
		return kept;
	}

	// for the tests
	public long rebuilds() {
		return rebuilds;
	}
}
