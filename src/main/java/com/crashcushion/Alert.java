package com.crashcushion;

import net.minecraft.client.resources.language.I18n;
import com.crashcushion.guard.BlockEntityGuard;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.concurrent.atomic.AtomicLong;

// Everything the mod can block. Each one counts its hits and shows on the HUD for a few seconds
// after the last one. Some are hit from the network thread, so the fields have to be thread safe.
public enum Alert {
	ENTITIES_DROPPED,
	PARTICLES,
	STOP_SOUND,
	BLOCK_ENTITIES {
		@Override
		protected long shown() {
			return BlockEntityGuard.loadedTotal();
		}
	},
	STRUCTURE,
	SOUND,
	TOTEM,
	MAP,
	PACKET,
	CHAT,
	DIALOG,
	ENTITY_RENDER,
	BLOCK_ENTITY_RENDER,
	BANNER,
	TEXT_DISPLAY,
	SHADOW,
	ENTITY_CROWD,
	TOAST,
	TEXT,
	ROTATION,
	RECOVERED;

	private static final Alert[] ALERTS = values();
	private static final long SHOW_MS = 5000;

	private final String key = "crashcushion.alert." + name();
	private final AtomicLong count = new AtomicLong();
	private volatile long lastHit;

	public void hit() {
		hit(1);
	}

	public void hit(long amount) {
		count.addAndGet(amount);
		lastHit = System.currentTimeMillis();
	}

	public long count() {
		return count.get();
	}

	protected long shown() {
		return count();
	}

	// for the log when a connection ends: what was going on just before
	public static String recent(long withinMs) {
		long now = System.currentTimeMillis();
		StringJoiner text = new StringJoiner(", ");
		text.setEmptyValue("none");
		for (Alert alert : ALERTS) {
			long ago = now - alert.lastHit;
			if (ago <= withinMs) text.add(alert.name().toLowerCase(Locale.ROOT) + " " + alert.count() + " (" + ago / 1000 + "s ago)");
		}
		return text.toString();
	}

	static void appendRecentMessages(List<String> messages) {
		long since = System.currentTimeMillis() - SHOW_MS;
		for (Alert alert : ALERTS) {
			if (alert.lastHit <= since) continue;
			messages.add(I18n.get(alert.key, alert.shown()));
		}
	}
}
