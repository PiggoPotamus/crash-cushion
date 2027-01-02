package com.crashcushion.guard.screen;

import com.crashcushion.config.Config;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.network.protocol.game.ClientboundUpdateAdvancementsPacket;
import net.minecraft.resources.Identifier;

// A flood of advancement updates is put together and applied once. A few per tick go straight through.
public final class AdvancementGuard {
	private static final int IMMEDIATE_PER_TICK = 8;
	private static final int MAX_PENDING_IDS = 4096;
	private Map<Identifier, AdvancementProgress> pending = new LinkedHashMap<>();
	private ClientboundUpdateAdvancementsPacket snapshot;
	private int updatesThisTick;
	private boolean showNotifications;
	private static boolean ticks; // nothing may be held back if it would never be let go

	public void accept(ClientboundUpdateAdvancementsPacket update, Consumer<ClientboundUpdateAdvancementsPacket> apply) {
		if (!Config.toastGuard || !ticks || ++updatesThisTick <= IMMEDIATE_PER_TICK) {
			flush(apply);
			apply.accept(update);
			return;
		}
		if (update.shouldReset()) {
			pending.clear();
			snapshot = update;
			return;
		}
		// Adding and removing have to stay in order: removing one also removes what comes after it in the tree.
		if (!update.added().isEmpty() || !update.removed().isEmpty() || update.progress().size() > MAX_PENDING_IDS) {
			flush(apply);
			apply.accept(update);
			return;
		}
		boolean policyChanged = !pending.isEmpty() && showNotifications != update.showAdvancements();
		boolean batchFull = update.progress().size() > MAX_PENDING_IDS - pending.size();
		if (policyChanged || batchFull) flush(apply);
		showNotifications = update.showAdvancements();
		pending.putAll(update.progress());
	}

	public void flush(Consumer<ClientboundUpdateAdvancementsPacket> apply) {
		if (snapshot != null) {
			var first = snapshot;
			snapshot = null;
			apply.accept(first);
		}
		if (!pending.isEmpty()) {
			// a new map, the packet keeps this one
			var progress = pending;
			pending = new LinkedHashMap<>();
			apply.accept(new ClientboundUpdateAdvancementsPacket(false, List.of(), Set.of(), progress, showNotifications));
		}
	}

	public void tick(Consumer<ClientboundUpdateAdvancementsPacket> apply) {
		ticks = true;
		updatesThisTick = 0;
		flush(apply);
	}
}
