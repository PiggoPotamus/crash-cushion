package com.crashcushion.guard;

import com.crashcushion.Config;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

// Client thread only. Keep a bounded set of inactive candidates with their
// original data. They have no active ticker or renderer while parked.
final class NearbyBlocks {
	private static final int MAX_WAITING = 32768; // sorting all of them takes about 9 ms
	private static final int MAX_SWAPS = 64;
	private static final int CLICK_PRIORITY_TICKS = 20;
	private static final double REINDEX_DISTANCE_SQUARED = 4 * 4;
	private final Map<BlockPos, BlockEntity> active = new HashMap<>();
	private final Map<BlockPos, BlockEntity> waiting = new HashMap<>();
	// Keep just one bit per refused block. Looking it up again shouldn't count it twice.
	private final Map<Long, BitSet> refused = new HashMap<>();
	private int refusedCount;
	private int bottom;
	private Vec3 origin = Vec3.ZERO;
	private final TreeSet<BlockPos> nearest = new TreeSet<>(Comparator
		.comparingDouble((BlockPos p) -> p.distToCenterSqr(origin)).thenComparingLong(BlockPos::asLong));
	// Reuse the candidate set across ticks. Distances are only comparable
	// while origin is fixed, so empty both sets before changing it.
	private final TreeSet<BlockPos> victims = new TreeSet<>(nearest.comparator());
	private boolean dirty;
	private int lastLimit;
	private BlockPos clicked;
	private int holdTicks;
	private boolean swapping;

	boolean swapping() {
		return swapping;
	}

	int activeCount() {
		return active.size();
	}

	int hidden() {
		return waiting.size() + refusedCount;
	}

	private static long chunk(int x, int z) {
		return (long) x << 32 | (z & 0xffffffffL);
	}

	private int index(BlockPos pos) {
		return ((pos.getY() - bottom) & 4095) << 8 | (pos.getZ() & 15) << 4 | (pos.getX() & 15);
	}

	void refuse(BlockPos pos, int minY) {
		if (waiting.remove(pos) != null) nearest.remove(pos);
		bottom = minY;
		var bits = refused.computeIfAbsent(chunk(pos.getX() >> 4, pos.getZ() >> 4), key -> new BitSet());
		int at = index(pos);
		if (!bits.get(at)) {
			bits.set(at);
			refusedCount++;
		}
	}

	boolean hasWaiting() {
		return !waiting.isEmpty();
	}

	// forgets the ones that are gone without us noticing
	void recount(ClientLevel level) {
		if (active.values().removeIf(entity -> !BlockEntityGuard.isLoaded(level, entity))) dirty = true;
	}

	void clear() {
		victims.clear();
		active.clear();
		waiting.clear();
		refused.clear();
		refusedCount = 0;
		nearest.clear();
		origin = Vec3.ZERO;
		clicked = null;
		holdTicks = 0;
		dirty = false;
	}

	void activate(BlockEntity entity) {
		forget(entity.getBlockPos());
		active.put(entity.getBlockPos(), entity);
	}

	void remove(BlockEntity entity) {
		if (active.remove(entity.getBlockPos(), entity)) dirty = true;
	}

	void forget(BlockPos pos) {
		if (waiting.remove(pos) != null) nearest.remove(pos);
		forgetRefused(pos);
	}

	private void forgetRefused(BlockPos pos) {
		if (refusedCount == 0) return;
		long key = chunk(pos.getX() >> 4, pos.getZ() >> 4);
		var bits = refused.get(key);
		if (bits != null && bits.get(index(pos))) {
			bits.clear(index(pos));
			refusedCount--;
			if (bits.isEmpty()) refused.remove(key);
		}
	}

	void unload(int x, int z) {
		if (refusedCount > 0) {
			var bits = refused.remove(chunk(x, z));
			if (bits != null) refusedCount -= bits.cardinality();
		}
		if (waiting.isEmpty()) return;
		waiting.keySet().removeIf(pos -> {
			if (pos.getX() >> 4 != x || pos.getZ() >> 4 != z) return false;
			nearest.remove(pos);
			return true;
		});
	}

	void park(BlockEntity entity, int minY) {
		BlockPos pos = entity.getBlockPos();
		if (nearest.size() >= MAX_WAITING && nearest.comparator().compare(pos, nearest.last()) > 0) {
			refuse(pos, minY);
			return;
		}
		forgetRefused(pos);
		waiting.put(pos, entity);
		nearest.add(pos);
		if (nearest.size() > MAX_WAITING) refuse(nearest.last(), minY);
		dirty = true;
	}

	// A click can arrive before the next tick or target a block just beyond
	// the distance cutoff. Make it available before vanilla handles the use.
	void interact(ClientLevel level, BlockPos pos, Vec3 eye) {
		if (waiting.isEmpty()) return;
		boolean parked = waiting.containsKey(pos);
		if (!parked && !active.containsKey(pos)) return;
		clicked = pos.immutable();
		holdTicks = CLICK_PRIORITY_TICKS;
		if (parked) rebalance(level, eye, true);
	}

	BlockEntity parked(BlockPos pos) {
		return waiting.get(pos);
	}

	void tick(ClientLevel level, Vec3 eye) {
		if (holdTicks > 0 && --holdTicks == 0) {
			clicked = null;
			dirty = true;
		}
		rebalance(level, eye, false);
	}

	private void rebalance(ClientLevel level, Vec3 eye, boolean interaction) {
		boolean moved = origin.distanceToSqr(eye) >= REINDEX_DISTANCE_SQUARED;
		if (waiting.isEmpty()) {
			// Keep the first overflow selection relative to the player.
			origin = eye;
			return;
		}
		int limit = Config.blockEntityGuard ? Config.blockEntityMaxTotal : Integer.MAX_VALUE;
		if (limit <= 0 || (!interaction && !dirty && !moved && limit == lastLimit)) return;
		if (moved) {
			nearest.clear();
			origin = eye;
			nearest.addAll(waiting.keySet());
		}
		lastLimit = limit;
		dirty = false;
		if (active.size() >= limit) selectVictims(interaction);

		try {
			if (interaction) {
				promote(level, clicked, limit, true);
				return;
			}
			for (int i = 0; i < MAX_SWAPS && !nearest.isEmpty(); i++) {
				if (!promote(level, nearest.first(), limit, false)) break;
			}
		} finally {
			victims.clear();
		}
	}

	// Only blocks farther away than the nearest waiting block can lose
	// their slot, except when a click takes priority over distance.
	private void selectVictims(boolean prioritiseClick) {
		int count = prioritiseClick ? 1 : MAX_SWAPS;
		var order = nearest.comparator();
		BlockPos closest = nearest.first();
		for (BlockPos pos : active.keySet()) {
			if (pos.equals(clicked)) continue;
			if (!prioritiseClick && order.compare(pos, closest) <= 0) continue;
			if (victims.size() == count && order.compare(pos, victims.first()) <= 0) continue;
			victims.add(pos);
			if (victims.size() > count) victims.pollFirst();
		}
	}

	// Return false once no remaining candidate can improve the selection.
	private boolean promote(ClientLevel level, BlockPos pos, int limit, boolean interaction) {
		BlockEntity next = waiting.get(pos);
		if (!level.hasChunkAt(pos) || !next.getType().isValid(level.getBlockState(pos))
				|| level.getChunkAt(pos).getBlockEntities().containsKey(pos)) {
			forget(pos);
			dirty = true;
			return true;
		}

		if (active.size() >= limit) {
			BlockPos victim = victims.pollLast();
			if (victim == null || (!interaction && nearest.comparator().compare(pos, victim) >= 0)) return false;
			BlockEntity old = active.get(victim);
			if (old == null || !old.isRemoved() && !level.hasChunkAt(victim)) return true;
			forget(pos);
			// already gone without us noticing, so its slot is free
			if (BlockEntityGuard.isLoaded(level, old)) parkActive(level, old);
			else active.remove(victim);
		} else {
			forget(pos);
		}
		level.setBlockEntity(next);
		refresh(level, pos);
		dirty = true;
		return true;
	}

	private void parkActive(ClientLevel level, BlockEntity entity) {
		BlockPos pos = entity.getBlockPos();
		swapping = true;
		try {
			level.removeBlockEntity(pos);
		} finally {
			swapping = false;
		}
		active.remove(pos, entity);
		park(entity, level.getMinY());
		refresh(level, pos);
	}

	private static void refresh(ClientLevel level, BlockPos pos) {
		var state = level.getBlockState(pos);
		level.sendBlockUpdated(pos, state, state, 2);
	}
}
