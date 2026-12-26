package com.crashcushion.guard;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CommandBlockEditScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.DropperBlockEntity;
import net.minecraft.world.level.block.entity.CopperGolemStatueBlockEntity;
import net.minecraft.world.level.block.entity.EnchantingTableBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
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
		if (!Config.blockEntityGuard || releasing) return false;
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
		Alert.BLOCK_ENTITIES.hit();
		return true;
	}

	static int pendingUpdates() {
		return PENDING.size();
	}

	private static void useLevel(ClientLevel level) {
		if (lastLevel == level) return;
		lastLevel = level;
		PENDING.clear();
		updatesThisTick = 0;
	}

	public static void tick(Minecraft mc) {
		useLevel(mc.level);
		if (mc.level != countedLevel) resetCounts(mc.level);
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
				listener.handleBlockEntityData(packet);
			}
		} finally {
			releasing = false;
		}
	}

	// --- how many are loaded. counts belong to one level, a new one starts from zero

	private static final NearbyBlocks NEARBY = new NearbyBlocks();
	private static int lightweightCount;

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
	private static @Nullable Level countedLevel;
	private static @Nullable BlockPos awaiting;
	private static @Nullable CommandBlockEntity reserved;
	private static boolean opening;

	private static void resetCounts(@Nullable Level level) {
		countedLevel = level;
		lightweightCount = 0;
		NEARBY.clear();
		opening = false;
		reserved = null;
		awaiting = null;
	}

	// Exact vanilla classes only. Modded subclasses can have renderers or tickers.
	private static boolean lightweight(BlockEntity entity) {
		Class<?> type = entity.getClass();
		return type == CommandBlockEntity.class || type == BarrelBlockEntity.class
			|| type == HopperBlockEntity.class || type == DispenserBlockEntity.class
			|| type == DropperBlockEntity.class;
	}

	public static boolean allowNew(Level level, BlockEntity entity) {
		if (level != countedLevel) resetCounts(level);
		boolean cheap = lightweight(entity);
		if (Config.blockEntityGuard && (cheap ? lightweightCount >= Config.blockEntityMaxLightweight
				: NEARBY.activeCount() >= Config.blockEntityMaxTotal)) {
			if (opening && reserved == null && entity instanceof CommandBlockEntity command
					&& entity.getBlockPos().equals(awaiting)) {
				reserved = command;
				return true;
			}
			if (!cheap) NEARBY.park(entity);
			Alert.BLOCK_ENTITIES.hit();
			return false;
		}
		if (cheap) {
			NEARBY.forget(entity.getBlockPos());
			lightweightCount++;
		} else {
			NEARBY.activate(entity);
		}
		return true;
	}

	public static void removed(Level level, BlockEntity entity) {
		if (level != countedLevel) return;
		if (entity == reserved) reserved = null;
		else if (lightweight(entity)) lightweightCount = Math.max(0, lightweightCount - 1);
		else NEARBY.remove(entity);
	}

	public static int loadedTotal() {
		return NEARBY.activeCount() + lightweightCount + (reserved == null ? 0 : 1);
	}

	// Level.getBlockEntity creates missing entities on demand. Reserve one slot only
	// during the actual client click, never during a chunk load or packet lookup.
	public static void beginEdit(Level level, BlockPos pos) {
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
	private static int beamsLeft;
	private static int airMarkersLeft;
	private static int errorMarkersLeft;

	public static void newFrame() {
		BLOCKS.newFrame(limit(Config.blockEntityRenderBudget));
		SIGNS.newFrame(limit(Config.signTextsPerFrame));
		beamsLeft = limit(Config.gatewayBeamsPerFrame);
		airMarkersLeft = limit(Config.structureMaxMarkersPerFrame);
		errorMarkersLeft = limit(Config.testErrorMarkersPerFrame);
		newPass();
	}

	// the main view gets the full budget even if a shader's shadow pass already used some
	public static void newPass() {
		BLOCKS.newPass();
		SIGNS.newPass();
	}

	private static int limit(int configured) {
		return Config.blockEntityGuard ? configured : Integer.MAX_VALUE;
	}

	public static boolean draw(BlockEntity blockEntity, Vec3 eye) {
		if (!Config.blockEntityGuard) return true;
		camera = eye;
		if (!BLOCKS.drawStrict(blockEntity.getBlockPos().distToCenterSqr(eye), renderCost(blockEntity))) {
			Alert.BLOCK_ENTITY_RENDER.hit();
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
		int letters = ((Letters) (Object) text).crashcushion$letters();
		if (letters == 0) return true;
		// An outline is the same text eight more times. Black glowing text always has one
		if (text.hasGlowingText() && (outlineNearby || text.getColor() == DyeColor.BLACK)) letters *= 9;
		if (SIGNS.drawStrict(pos.distToCenterSqr(camera), (letters + LETTERS_PER_SIGN - 1) / LETTERS_PER_SIGN)) return true;
		Alert.BLOCK_ENTITY_RENDER.hit();
		return false;
	}

	// on SignText, which never changes, so it is counted once and not every frame
	public interface Letters {
		int crashcushion$letters();
	}

	public static int letters(SignText text) {
		int letters = 0;
		for (Component line : text.getMessages(false)) letters += Math.min(TextGuard.length(line, LETTERS_PER_LINE), LETTERS_PER_LINE);
		return letters;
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
			case CopperGolemStatueBlockEntity statue -> 4;
			case CampfireBlockEntity campfire -> itemsCost(campfire.getItems(), 2); // flat items have more sides than blocks
			case ShelfBlockEntity shelf -> itemsCost(shelf.getItems(), 1);
			case TrialSpawnerBlockEntity spawner -> 8;
			case SpawnerBlockEntity spawner -> spawnerCost((SpawnerMob) spawner.getSpawner());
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

	// spawners draw a whole mob: 4096 dragon spawners are 4096 dragons
	private static int spawnerCost(SpawnerMob spawner) {
		if (spawner.crashcushion$hasFailed()) return 1;
		Entity mob = spawner.crashcushion$mob();
		// not made yet: expensive, so a wall of new ones is spread over a few frames
		return mob == null ? 40 : (int) Math.clamp(EntityGuard.cost(mob.getType()), 4, 8192);
	}
}
