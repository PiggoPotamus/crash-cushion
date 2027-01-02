package com.crashcushion.alert;

import com.crashcushion.config.Config;
import com.crashcushion.guard.DrawPass;
import com.crashcushion.guard.block.BlockEntityGuard;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import net.minecraft.client.resources.language.I18n;
import org.jspecify.annotations.Nullable;

// Everything the mod can block. Each one counts its hits and shows on the HUD for a few seconds
// after the last one. Some are hit from the network thread, so the fields have to be thread safe.
public enum Alert {
	ENTITIES_DROPPED,
	PLAYERS(true),
	PARTICLES(true),
	STOP_SOUND,
	BLOCK_ENTITIES(true),
	BLOCK_UPDATES,
	STRUCTURE(true),
	SOUND,
	TOTEM,
	MAP,
	PACKET,
	CHAT,
	DIALOG,
	DIALOG_SPAM,
	DIALOGS_OFF,
	ENTITY_RENDER(true),
	SIGN_TEXT(true),
	BANNER(true),
	TEXT_DISPLAY(true),
	NAMES(true),
	ITEMS(true),
	SHADOW(true),
	TOAST,
	TEXT,
	TEXT_CUT,
	ROTATION,
	RECOVERED;

	private static final Alert[] ALERTS = values();
	private static final long SHOW_MS = 5000;
	private static final long ENOUGH_MS = 10_000;
	private static final long AGAIN_MS = 60_000;
	private static final long WHY_MS = 2000;

	private final String key = "crashcushion.alert." + name();
	private final AtomicLong count = new AtomicLong();
	private volatile long lastHit;
	private volatile long since; // the first hit of this row of them
	private volatile @Nullable Why why;
	private volatile long whyAt;
	private volatile long before; // hits on earlier servers
	private int skipped;
	private @Nullable Why skippedBy;
	private volatile int lastFrame;
	private final boolean quiet; // next to a big build these never stop, so they only show for a while

	Alert() {
		this(false);
	}

	Alert(boolean quiet) {
		this.quiet = quiet;
	}

	public void hit(Why why) {
		hit(why, 1);
	}

	public void hit(Why why, long amount) {
		if (quiet && DrawPass.shadows()) return; // nobody misses those
		count.addAndGet(amount);
		long now = System.currentTimeMillis();
		because(why, now);
		hitAt(now);
	}

	// With two reasons at once it goes from one to the other slowly enough to read.
	private void because(Why now, long time) {
		if (now == why || time - whyAt < WHY_MS) return;
		why = now;
		whyAt = time;
	}

	void hitAt(long now) {
		boolean shownEnough = lastHit - since >= ENOUGH_MS;
		if (now - lastHit > (shownEnough ? AGAIN_MS : SHOW_MS)) since = now;
		lastHit = now;
	}

	boolean visible(long now) {
		if (now - lastHit >= SHOW_MS || !hasMessage(null)) return false;
		return !quiet || now - since < ENOUGH_MS;
	}

	// also for where the HUD isn't drawn
	public String message() {
		return message(null);
	}

	private String message(@Nullable Blocks blocks) {
		return verbose(I18n.get(key, shown(blocks)), why);
	}

	static String verbose(String message, @Nullable Why why) {
		return Config.verboseAlerts && why != null ? message + ": " + why.text() : message;
	}

	public long count() {
		return count.get();
	}

	// The HUD can run between counting blocks and counting sign text.
	public void skipped(Why why) {
		if (!DrawPass.main()) return;
		skipped++;
		skippedBy = why;
	}

	public void finishFrame() {
		if (skipped == 0 && lastFrame == 0) return;
		lastFrame = skipped;
		skipped = 0;
		if (lastFrame > 0) hit(skippedBy, lastFrame);
	}

	public record Blocks(int hidden, int pending) {}

	private boolean hasMessage(@Nullable Blocks blocks) {
		return switch (this) {
			case BLOCK_ENTITIES, BLOCK_UPDATES, SIGN_TEXT -> shown(blocks) > 0;
			default -> true;
		};
	}

	private long shown(@Nullable Blocks blocks) {
		return switch (this) {
			case BLOCK_ENTITIES -> (long) (blocks == null ? BlockEntityGuard.hidden() : blocks.hidden) + lastFrame;
			case BLOCK_UPDATES -> blocks == null ? BlockEntityGuard.pendingUpdates() : blocks.pending;
			case SIGN_TEXT -> lastFrame;
			default -> count() - before;
		};
	}

	// after leaving a server, so the next one starts at zero
	public static void leftServer() {
		for (Alert alert : ALERTS) {
			alert.before = alert.count();
			alert.lastHit = alert.since = alert.whyAt = 0;
			alert.why = null;
			alert.lastFrame = alert.skipped = 0;
		}
	}

	// for the log when a connection ends: what was going on just before
	public static String recent(long withinMs) {
		return recent(withinMs, null);
	}

	public static String recent(long withinMs, @Nullable Blocks blocks) {
		long now = System.currentTimeMillis();
		StringJoiner text = new StringJoiner(", ");
		text.setEmptyValue("none");
		for (Alert alert : ALERTS) {
			long ago = now - alert.lastHit;
			if (ago > withinMs || !alert.hasMessage(blocks)) continue;
			text.add(alert.name().toLowerCase(Locale.ROOT) + " " + alert.shown(blocks) + " (" + ago / 1000 + "s ago)");
		}
		return text.toString();
	}

	// the same for the disconnect screen, null if nothing did
	public static @Nullable String recentMessages(long withinMs, @Nullable Blocks blocks) {
		long since = System.currentTimeMillis() - withinMs;
		String text = Arrays.stream(ALERTS).filter(alert -> alert.lastHit > since && alert.hasMessage(blocks))
			.sorted(Comparator.comparingLong((Alert alert) -> -alert.lastHit)).limit(3)
			.map(alert -> alert.message(blocks)).collect(Collectors.joining(", "));
		return text.isEmpty() ? null : text;
	}

	static void appendRecentMessages(List<String> messages) {
		long now = System.currentTimeMillis();
		for (Alert alert : ALERTS) {
			if (alert.visible(now)) messages.add(alert.message());
		}
	}
}
