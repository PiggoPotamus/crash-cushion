package com.crashcushion.guard;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CommandBlockEditScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.DaylightDetectorBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.DropperBlockEntity;
import net.minecraft.world.level.block.entity.CopperGolemStatueBlockEntity;
import net.minecraft.world.level.block.entity.EnchantingTableBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

// Limits for block entities: how many are loaded, how many update per tick, and how much is drawn.
public final class BlockEntityGuard {
	public interface SpawnerMob {
		@Nullable Entity crashcushion$mob();

		boolean crashcushion$hasFailed();
	}

	private BlockEntityGuard() {}

	// --- updates: the latest one per block waits here and a few hundred are applied per tick

	private static final LinkedHashMap<BlockPos, ClientboundBlockEntityDataPacket> PENDING = new LinkedHashMap<>();
	private static int updatesThisTick;
	private static boolean releasing;
	private static ClientLevel lastLevel;

	// true = it waits for a later tick
	public static boolean holdUpdate(ClientLevel level, ClientboundBlockEntityDataPacket packet) {
		useLevel(level);
		if (releasing) return false;
		if (!Config.blockEntityGuard) {
			PENDING.remove(packet.getPos());
			return false;
		}
		// Only the first reply for the clicked position can jump the queue.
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
		Alert.BLOCK_UPDATES.hit();
		return true;
	}

	public static int pendingUpdates() {
		return PENDING.size();
	}

	public static void clearLevel() {
		useLevel(null);
		resetCounts(null);
	}

	private static void useLevel(@Nullable ClientLevel level) {
		if (lastLevel == level) return;
		lastLevel = level;
		PENDING.clear();
		updatesThisTick = 0;
	}

	public static void tick(Minecraft mc) {
		useLevel(mc.level);
		if (mc.level != countedLevel) resetCounts(mc.level);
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

	// --- how many are loaded. counts belong to one level, a new one starts from zero

	private static final NearbyBlocks NEARBY = new NearbyBlocks();
	private static final Set<BlockEntity> LIGHTWEIGHT = new HashSet<>();
	private static final int RECOUNT_TICKS = 100;
	private static boolean refused;
	private static int sinceRecount;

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
		if (level == countedLevel && Config.blockEntityGuard) NEARBY.interact(level, pos, eye);
	}

	public static @Nullable BlockEntity parked(Level level, BlockPos pos) {
		return level == countedLevel ? NEARBY.parked(pos) : null;
	}

	public static void forget(Level level, BlockPos pos) {
		if (level != countedLevel) return;
		NEARBY.forget(pos);
		if (!NEARBY.swapping()) PENDING.remove(pos);
	}

	public static void unload(Level level, int x, int z) {
		if (level != countedLevel) return;
		NEARBY.unload(x, z);
		if (!PENDING.isEmpty()) {
			PENDING.keySet().removeIf(pos -> (pos.getX() >> 4) == x && (pos.getZ() >> 4) == z);
		}
	}

	// Also for chunks that the game throws away without unloading them.
	public static void unload(LevelChunk self) {
		if (self.getLevel() != countedLevel) return;
		unload(self.getLevel(), self.getPos().x(), self.getPos().z());
		for (BlockEntity entity : self.getBlockEntities().values()) removed(self.getLevel(), entity);
	}

	private static @Nullable Level countedLevel;
	private static @Nullable BlockPos awaiting;
	private static @Nullable CommandBlockEntity reserved;
	private static boolean opening;

	private static void resetCounts(@Nullable Level level) {
		countedLevel = level;
		LIGHTWEIGHT.clear();
		refused = false;
		sinceRecount = 0;
		NEARBY.clear();
		opening = false;
		reserved = null;
		awaiting = null;
	}

	// Nothing extra is drawn for these and they don't tick here. Exact vanilla classes only, a mod's can do both.
	private static final Set<Class<?>> CHEAP = Set.of(CommandBlockEntity.class, BarrelBlockEntity.class, HopperBlockEntity.class,
		DispenserBlockEntity.class, DropperBlockEntity.class, ComparatorBlockEntity.class, FurnaceBlockEntity.class, SmokerBlockEntity.class,
		BlastFurnaceBlockEntity.class, CrafterBlockEntity.class, BrewingStandBlockEntity.class, BeehiveBlockEntity.class, DaylightDetectorBlockEntity.class);

	private static boolean lightweight(BlockEntity entity) {
		return CHEAP.contains(entity.getClass());
	}

	public static boolean allowNew(Level level, BlockEntity entity) {
		if (level != Minecraft.getInstance().level) return true; // a preview or another world that a mod made
		if (level != countedLevel) resetCounts(level);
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
			Alert.BLOCK_ENTITIES.hit();
			return false;
		}
		if (cheap) {
			NEARBY.forget(entity.getBlockPos());
			LIGHTWEIGHT.add(entity);
		} else {
			NEARBY.activate(entity);
		}
		return true;
	}

	public static void removed(Level level, BlockEntity entity) {
		if (level != countedLevel) return;
		if (entity == reserved) reserved = null;
		else if (lightweight(entity)) LIGHTWEIGHT.remove(entity);
		else NEARBY.remove(entity);
	}

	public static int loadedTotal() {
		return NEARBY.activeCount() + LIGHTWEIGHT.size() + (reserved == null ? 0 : 1);
	}

	// Level.getBlockEntity creates missing entities on demand. Reserve one slot only
	// during the actual client click, never during a chunk load or packet lookup.
	public static void beginEdit(Level level, BlockPos pos) {
		if (level != Minecraft.getInstance().level) return;
		if (level != countedLevel) resetCounts(level);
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

	// --- drawing budgets

	private static final NearestBudget BLOCKS = new NearestBudget();
	private static final NearestBudget SIGNS = new NearestBudget();
	private static final int LETTERS_PER_SIGN = 64; // a full sign without an outline counts as one
	private static final int LETTERS_PER_LINE = 45; // no more of the thinnest ones fit
	private static Vec3 camera = Vec3.ZERO;
	// no limit until the first frame, or they would stay hidden if nothing resets them
	private static int beamsLeft = Integer.MAX_VALUE;
	private static int airMarkersLeft = Integer.MAX_VALUE;
	private static final int FULL_AIR_BOXES = 8; // about 4 ms together
	private static long airBlocksLeft = Long.MAX_VALUE;
	private static int errorMarkersLeft = Integer.MAX_VALUE;

	public static void newFrame() {
		Alert.BLOCK_ENTITIES.finishFrame();
		Alert.SIGN_TEXT.finishFrame();
		BLOCKS.newFrame(limit(Config.blockEntityRenderBudget));
		SIGNS.newFrame(limit(Config.signTextsPerFrame));
		newPass();
	}

	public static void newPass() {
		BLOCKS.newPass();
		SIGNS.newPass();
		beamsLeft = limit(Config.gatewayBeamsPerFrame);
		airMarkersLeft = limit(Config.structureMaxMarkersPerFrame);
		airBlocksLeft = (long) FULL_AIR_BOXES * Config.structureMaxShowAirVolume;
		errorMarkersLeft = limit(Config.testErrorMarkersPerFrame);
	}

	private static int limit(int configured) {
		return Config.blockEntityGuard ? configured : Integer.MAX_VALUE;
	}

	public static boolean draw(BlockEntity blockEntity, Vec3 eye) {
		if (!Config.blockEntityGuard) return true;
		camera = eye;
		if (!BLOCKS.drawStrict(blockEntity.getBlockPos().distToCenterSqr(eye), renderCost(blockEntity))) {
			Alert.BLOCK_ENTITIES.skipped();
			return false;
		}
		return true;
	}

	public static boolean drawBeam() {
		return beamsLeft-- > 0;
	}

	// the text costs far more than the sign. Nearest signs come first here too
	public static boolean drawSignText(SignText text, BlockPos pos, boolean outlineNearby) {
		if (!Config.blockEntityGuard) return true;
		boolean filtered = Minecraft.getInstance().isTextFilteringEnabled(); // then it's another text
		int letters = (Object) text instanceof Letters counted ? counted.crashcushion$letters(filtered) : letters(text, filtered);
		if (letters == 0) return true;
		// An outline is the same text eight more times. Black glowing text always has one
		if (text.hasGlowingText() && (outlineNearby || text.getColor() == DyeColor.BLACK)) letters *= 9;
		if (SIGNS.drawStrict(pos.distToCenterSqr(camera), (letters + LETTERS_PER_SIGN - 1) / LETTERS_PER_SIGN)) return true;
		Alert.SIGN_TEXT.skipped();
		return false;
	}

	// on SignText, which never changes, so it is counted once for each font and not every frame
	public interface Letters {
		int crashcushion$letters(boolean filtered);
	}

	public static int letters(SignText text, boolean filtered) {
		int letters = 0;
		for (Component line : text.getMessages(filtered)) {
			letters += Math.min(TextGuard.length(line, LETTERS_PER_LINE), LETTERS_PER_LINE);
			// less than elsewhere, a letter on a sign already counts as four
			if (TextDisplayGuard.TEXT_IN_ORDER) letters += TextDisplayGuard.textureChanges(TextGuard.clip(line, LETTERS_PER_LINE).getVisualOrderText(), new Object[1]) / 5;
		}
		return letters;
	}

	// each block in the box is looked at every frame, whether it's air or not
	public static boolean lookForAir(long volume) {
		if (volume > Config.structureMaxShowAirVolume || volume > airBlocksLeft) return false;
		airBlocksLeft -= volume;
		return true;
	}

	public static boolean drawAirMarker() {
		if (airMarkersLeft-- > 0) return true;
		Alert.STRUCTURE.hit();
		return false;
	}

	public static boolean drawErrorMarker() {
		if (errorMarkersLeft-- > 0) return true;
		Alert.STRUCTURE.hit();
		return false;
	}

	private static int renderCost(BlockEntity blockEntity) {
		return switch (blockEntity) {
			case TheEndPortalBlockEntity portal -> 4; // end gateways extend this too
			case BannerBlockEntity banner -> 4; // pole, flag and colour; layers have their own budget
			case EnchantingTableBlockEntity table -> 4; // the book
			case BeaconBlockEntity beacon -> 1 + (beacon.getBeamSections().size() - 1) / 2; // one for every color above it
			case CopperGolemStatueBlockEntity statue -> 4;
			case CampfireBlockEntity campfire -> itemsCost(campfire.getItems(), 2); // flat items have more sides than blocks
			case ShelfBlockEntity shelf -> itemsCost(shelf.getItems(), 1);
			case TrialSpawnerBlockEntity spawner -> spawner.getState().hasSpinningMob()
				? spawnerCost(spawner.getTrialSpawner().getStateData()) : 1;
			case SpawnerBlockEntity spawner -> spawnerCost(spawner.getSpawner());
			default -> 1;
		};
	}

	private static int itemsCost(List<ItemStack> items, int each) {
		int cost = 1;
		for (ItemStack item : items) {
			if (!item.isEmpty()) cost += each;
		}
		return cost;
	}

	private static final int MAX_SPAWNER_RIDERS = 16;

	// Only the mob at the bottom is drawn, but the game makes everything that rides it too.
	public static CompoundTag withoutPile(CompoundTag mob) {
		if (!Config.blockEntityGuard || ridersLeft(mob, MAX_SPAWNER_RIDERS) >= 0) return mob;
		CompoundTag alone = new CompoundTag();
		for (String key : mob.keySet()) {
			if (!key.equals("Passengers")) alone.put(key, mob.get(key));
		}
		return alone;
	}

	// below zero when there are more
	private static int ridersLeft(CompoundTag mob, int left) {
		ListTag riders = mob.getListOrEmpty("Passengers");
		left -= riders.size();
		for (int i = 0; i < riders.size() && left >= 0; i++) left = ridersLeft(riders.getCompoundOrEmpty(i), left);
		return left;
	}

	// spawners draw a whole mob: 4096 dragon spawners are 4096 dragons
	private static int spawnerCost(Object maker) {
		if (!(maker instanceof SpawnerMob spawner)) return 40;
		if (spawner.crashcushion$hasFailed()) return 1;
		Entity mob = spawner.crashcushion$mob();
		// not made yet: expensive, so a wall of new ones is spread over a few frames
		return mob == null ? 40 : (int) Math.clamp(EntityGuard.cost(mob.getType()), 4, 8192);
	}
}
