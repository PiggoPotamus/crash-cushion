package com.crashcushion.guard.block;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.recover.FreezeGuard;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CommandBlockEditScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.DaylightDetectorBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.DropperBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

// How many block entities are loaded and how many update per tick. What's drawn is in BlockEntityDrawing.
public final class BlockEntityGuard {
	// The latest update for each block. A few hundred are applied per tick.
	private static final LinkedHashMap<BlockPos, ClientboundBlockEntityDataPacket> PENDING = new LinkedHashMap<>();
	private static int updatesThisTick;
	private static boolean releasing;

	private static final NearbyBlocks NEARBY = new NearbyBlocks();
	private static final Set<BlockEntity> LIGHTWEIGHT = new HashSet<>();
	private static final int RECOUNT_TICKS = 100;
	private static boolean refused;
	private static int sinceRecount;

	private static @Nullable Level current; // the world all of this is about
	private static @Nullable BlockPos awaiting;
	private static @Nullable CommandBlockEntity reserved;
	private static boolean opening;

	// Nothing extra is drawn for these and they don't tick here. Exact vanilla classes only, a mod's can do both.
	private static final Set<Class<?>> CHEAP = Set.of(
		CommandBlockEntity.class, BarrelBlockEntity.class, HopperBlockEntity.class, DispenserBlockEntity.class,
		DropperBlockEntity.class, ComparatorBlockEntity.class, FurnaceBlockEntity.class, SmokerBlockEntity.class,
		BlastFurnaceBlockEntity.class, CrafterBlockEntity.class, BrewingStandBlockEntity.class, BeehiveBlockEntity.class,
		DaylightDetectorBlockEntity.class
	);

	private BlockEntityGuard() {}

	// true = it waits for a later tick
	public static boolean holdUpdate(ClientLevel level, ClientboundBlockEntityDataPacket packet) {
		useLevel(level);
		if (releasing) return false;
		// the game ignores the ones for another block, and keeping them would fill your memory
		if (!packet.getType().isValid(level.getBlockState(packet.getPos()))) return false;
		if (!Config.blockEntityGuard) {
			PENDING.remove(packet.getPos());
			return false;
		}
		// the one you just opened goes first, once
		if (packet.getPos().equals(awaiting) && Minecraft.getInstance().gui.screen() instanceof CommandBlockEditScreen) {
			awaiting = null;
			PENDING.remove(packet.getPos());
			updatesThisTick++;
			return false;
		}
		if (PENDING.isEmpty() && updatesThisTick < Config.blockEntityUpdatesPerTick) {
			updatesThisTick++;
			return false;
		}
		PENDING.put(packet.getPos(), packet); // newest data wins, but keeps its place in line
		Alert.BLOCK_UPDATES.hit(Why.BLOCK_UPDATES);
		return true;
	}

	public static int pendingUpdates() {
		return PENDING.size();
	}

	public static void clearLevel() {
		useLevel(null);
	}

	public static void tick(Minecraft mc) {
		useLevel(mc.level);
		if (mc.level != null && (refused || NEARBY.hasWaiting()) && ++sinceRecount >= RECOUNT_TICKS) recount(mc.level);
		if (mc.level != null && mc.player != null) NEARBY.tick(mc.level, mc.player.getEyePosition());
		if (!(mc.gui.screen() instanceof CommandBlockEditScreen)) {
			awaiting = null;
			if (reserved != null) releaseSlot(mc.level);
		}
		updatesThisTick = 0;
		if (PENDING.isEmpty()) return;
		ClientPacketListener listener = mc.getConnection();
		if (listener == null) return;

		int limit = Config.blockEntityGuard ? Config.blockEntityUpdatesPerTick : Integer.MAX_VALUE;
		releasing = true;
		try {
			while (!PENDING.isEmpty() && updatesThisTick < limit) {
				ClientboundBlockEntityDataPacket packet = PENDING.pollFirstEntry().getValue();
				updatesThisTick++;
				FreezeGuard.late(listener, packet, () -> listener.handleBlockEntityData(packet));
			}
		} finally {
			releasing = false;
		}
	}

	public static int hidden() {
		return NEARBY.hidden();
	}

	static boolean isLoaded(Level level, BlockEntity entity) {
		BlockPos pos = entity.getBlockPos();
		if (entity.isRemoved()) return false;
		LevelChunk chunk = level.getChunkAt(pos);
		// Outside the view distance the game says the chunk is empty, but it can still be in memory.
		return chunk instanceof EmptyLevelChunk || chunk.getBlockEntities().get(pos) == entity;
	}

	// Only when something didn't fit: maybe there is room and a removal was missed.
	private static void recount(ClientLevel level) {
		refused = false;
		sinceRecount = 0;
		LIGHTWEIGHT.removeIf(entity -> !isLoaded(level, entity));
		NEARBY.recount(level);
	}

	public static void interact(ClientLevel level, BlockPos pos, Vec3 eye) {
		if (level == current && Config.blockEntityGuard) NEARBY.interact(level, pos, eye);
	}

	public static @Nullable BlockEntity parked(Level level, BlockPos pos) {
		return level == current ? NEARBY.parked(pos) : null;
	}

	public static void forget(Level level, BlockPos pos) {
		if (level != current) return;
		NEARBY.forget(pos);
		if (!NEARBY.swapping()) PENDING.remove(pos);
	}

	public static void unload(Level level, int x, int z) {
		if (level != current) return;
		NEARBY.unload(x, z);
		if (!PENDING.isEmpty()) {
			PENDING.keySet().removeIf(pos -> (pos.getX() >> 4) == x && (pos.getZ() >> 4) == z);
		}
	}

	// Also for chunks that the game throws away without unloading them.
	public static void unload(LevelChunk self) {
		if (self.getLevel() != current) return;
		unload(self.getLevel(), self.getPos().x(), self.getPos().z());
		for (BlockEntity entity : self.getBlockEntities().values()) removed(self.getLevel(), entity);
	}

	private static void useLevel(@Nullable Level level) {
		if (level == current) return;
		current = level;
		PENDING.clear();
		updatesThisTick = 0;
		LIGHTWEIGHT.clear();
		refused = false;
		sinceRecount = 0;
		NEARBY.clear();
		opening = false;
		reserved = null;
		awaiting = null;
	}

	private static boolean lightweight(BlockEntity entity) {
		return CHEAP.contains(entity.getClass());
	}

	public static boolean allowNew(Level level, BlockEntity entity) {
		if (level != Minecraft.getInstance().level) return true; // a preview or another world that a mod made
		useLevel(level);
		boolean cheap = lightweight(entity);
		if (Config.blockEntityGuard && (cheap ? LIGHTWEIGHT.size() >= Config.blockEntityMaxLightweight
				: NEARBY.activeCount() >= Config.blockEntityMaxTotal)) {
			if (opening && reserved == null && entity instanceof CommandBlockEntity command
					&& entity.getBlockPos().equals(awaiting)) {
				NEARBY.forget(entity.getBlockPos());
				reserved = command;
				return true;
			}
			refused = true;
			if (cheap) NEARBY.refuse(entity.getBlockPos(), level.getMinY());
			else NEARBY.park(entity, level.getMinY());
			Alert.BLOCK_ENTITIES.hit(cheap ? Why.SIMPLE_BLOCKS : Why.BLOCKS_LOADED);
			return false;
		}
		if (cheap) {
			NEARBY.forget(entity.getBlockPos());
			LIGHTWEIGHT.add(entity);
		} else {
			NEARBY.activate((ClientLevel) level, entity);
		}
		return true;
	}

	public static void removed(Level level, BlockEntity entity) {
		if (level != current) return;
		if (entity == reserved) reserved = null;
		else if (lightweight(entity)) LIGHTWEIGHT.remove(entity);
		else NEARBY.remove(entity);
	}

	// The game makes a missing block entity when something asks for it. Only a click gets a place for that.
	public static void beginEdit(Level level, BlockPos pos) {
		if (level != Minecraft.getInstance().level) return;
		useLevel(level);
		if (reserved != null && !reserved.getBlockPos().equals(pos)) releaseSlot(level);
		awaiting = pos.immutable();
		opening = true;
	}

	public static void endLookup() {
		opening = false;
	}

	private static void releaseSlot(Level level) {
		BlockPos pos = reserved.getBlockPos();
		if (level.hasChunkAt(pos) && level.getChunkAt(pos).getBlockEntities().get(pos) == reserved)
			level.removeBlockEntity(pos);
		reserved = null;
	}
}
