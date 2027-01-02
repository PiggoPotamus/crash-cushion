package com.crashcushion.guard.screen;

import com.crashcushion.CrashCushion;
import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

// Vanilla adds advancements by going through the list again and again until every parent was found. That
// is one pass per advancement if the list is backwards, so work out the order it ends up with instead.
// It also draws and removes a branch by calling itself, so a branch can only be so long.
public final class AdvancementOrder {
	private static final int MAX_DEPTH = 1000; // the longest in vanilla is about 10
	private static final int MAX_IN_TAB = 1024; // vanilla has about 60, the largest data packs a few hundred
	private static final int FEW_PASSES = 16;

	private AdvancementOrder() {}

	// Returns the same list if there is nothing wrong with it, which is every normal one.
	public static Iterable<AdvancementHolder> sorted(Iterable<AdvancementHolder> added,
			Function<Identifier, @Nullable AdvancementNode> known) {
		if (!Config.vanillaCrashFixes || !CrashCushion.onClientThread()) return added;
		List<AdvancementHolder> all = new ArrayList<>();
		Map<Identifier, Integer> places = new HashMap<>();
		for (AdvancementHolder holder : added) {
			places.put(holder.id(), all.size());
			all.add(holder);
		}
		int[] depth = new int[all.size()];
		int[] pass = new int[all.size()]; // the one vanilla would add it in
		int passes = 0;
		boolean tooDeep = false;
		ArrayDeque<Integer> branch = new ArrayDeque<>();
		for (int i = 0; i < depth.length; i++) {
			// up to the first parent that is done, and then back down
			for (Integer at = i; at != null && depth[at] == 0; ) {
				branch.push(at);
				depth[at] = 1; // so advancements that are each other's parent end
				Identifier parent = parent(all.get(at));
				at = parent == null ? null : places.get(parent);
			}
			while (!branch.isEmpty()) {
				int at = branch.pop();
				Identifier parent = parent(all.get(at));
				Integer above = parent == null ? null : places.get(parent);
				if (above != null) {
					depth[at] = depth[above] + 1;
					pass[at] = pass[above] + (above < at ? 0 : 1);
				} else if (parent != null) {
					depth[at] = depth(known.apply(parent)) + 1;
				}
				passes = Math.max(passes, pass[at]);
				tooDeep |= depth[at] > MAX_DEPTH;
			}
		}
		if (!tooDeep && passes < FEW_PASSES) return added;
		if (tooDeep) Alert.PACKET.hit(Why.ADVANCEMENTS);
		List<Integer> order = new ArrayList<>();
		for (int i = 0; i < depth.length; i++) if (depth[i] <= MAX_DEPTH) order.add(i);
		order.sort(Comparator.comparingInt(i -> pass[i]));
		return order.stream().map(all::get).toList();
	}

	public static boolean tabFull(int widgets) {
		if (!Config.vanillaCrashFixes || widgets < MAX_IN_TAB) return false;
		Alert.PACKET.hit(Why.ADVANCEMENTS);
		return true;
	}

	private static @Nullable Identifier parent(AdvancementHolder holder) {
		return holder.value().parent().orElse(null);
	}

	private static int depth(@Nullable AdvancementNode node) {
		int depth = 0;
		for (; node != null; node = node.parent()) depth++;
		return depth;
	}
}
