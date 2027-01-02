package com.crashcushion.guard.block;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.NearestBudget;
import com.crashcushion.guard.entity.EntityGuard;
import com.crashcushion.guard.text.TextDisplayGuard;
import com.crashcushion.guard.text.TextGuard;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.entity.CopperGolemStatueBlockEntity;
import net.minecraft.world.level.block.entity.EnchantingTableBlockEntity;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

// How many block entities, signs and markers are drawn per frame, nearest first.
public final class BlockEntityDrawing {
	private static final NearestBudget BLOCKS = new NearestBudget();
	private static final NearestBudget SIGNS = new NearestBudget();
	public static final int GATEWAY_BEAMS_PER_FRAME = 32;
	public static final int AIR_MARKERS_PER_FRAME = 20000;
	public static final int ERROR_MARKERS_PER_FRAME = 256;
	public static final int MAX_AIR_VOLUME = 32768;
	private static final int FULL_AIR_BOXES = 8; // about 4 ms together
	private static final int MAX_SPAWNER_RIDERS = 16;
	private static final int MAX_TEST_MARKERS = 1024;
	private static final int LETTERS_PER_SIGN = 64; // a full sign without an outline counts as one
	private static final int LETTERS_PER_LINE = 45; // no more of the thinnest ones fit

	private static Vec3 camera = Vec3.ZERO;
	// no limit until the first frame, or they would stay hidden if nothing resets them
	private static int beamsLeft = Integer.MAX_VALUE;
	private static int airMarkersLeft = Integer.MAX_VALUE;
	private static long airBlocksLeft = Long.MAX_VALUE;
	private static int errorMarkersLeft = Integer.MAX_VALUE;

	public interface SpawnerMob {
		@Nullable Entity crashcushion$mob();

		boolean crashcushion$hasFailed();
	}

	// on SignText, which never changes, so it is counted once for each font and not every frame
	public interface Letters {
		int crashcushion$letters(boolean filtered);
	}

	private BlockEntityDrawing() {}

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
		beamsLeft = limit(GATEWAY_BEAMS_PER_FRAME);
		airMarkersLeft = limit(AIR_MARKERS_PER_FRAME);
		airBlocksLeft = (long) FULL_AIR_BOXES * MAX_AIR_VOLUME;
		errorMarkersLeft = limit(ERROR_MARKERS_PER_FRAME);
	}

	private static int limit(int configured) {
		return Config.blockEntityGuard ? configured : Integer.MAX_VALUE;
	}

	public static boolean draw(BlockEntity blockEntity, Vec3 eye) {
		if (!Config.blockEntityGuard) return true;
		camera = eye;
		if (!BLOCKS.drawStrict(blockEntity.getBlockPos().distToCenterSqr(eye), renderCost(blockEntity))) {
			Alert.BLOCK_ENTITIES.skipped(Why.BLOCKS_DRAWN);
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
		if (SIGNS.drawStrict(pos.distToCenterSqr(camera), Math.ceilDiv(letters, LETTERS_PER_SIGN))) return true;
		Alert.SIGN_TEXT.skipped(Why.SIGNS);
		return false;
	}

	public static int letters(SignText text, boolean filtered) {
		int letters = 0;
		for (Component line : text.getMessages(filtered)) {
			letters += Math.min(TextGuard.length(line, LETTERS_PER_LINE), LETTERS_PER_LINE);
			// less than elsewhere, a letter on a sign already counts as four
			if (TextDisplayGuard.TEXT_IN_ORDER) {
				Component shown = TextGuard.clip(line, LETTERS_PER_LINE);
				letters += TextDisplayGuard.textureChanges(shown.getVisualOrderText(), new Object[1]) / 5;
			}
		}
		return letters;
	}

	// each block in the box is looked at every frame, whether it's air or not
	public static boolean lookForAir(long volume) {
		if (volume > MAX_AIR_VOLUME || volume > airBlocksLeft) return false;
		airBlocksLeft -= volume;
		return true;
	}

	public static boolean drawAirMarker() {
		if (airMarkersLeft-- > 0) return true;
		Alert.STRUCTURE.hit(Why.MARKERS);
		return false;
	}

	public static boolean drawErrorMarker() {
		if (errorMarkersLeft-- > 0) return true;
		Alert.STRUCTURE.hit(Why.MARKERS);
		return false;
	}

	private static int renderCost(BlockEntity blockEntity) {
		return switch (blockEntity) {
			case TheEndPortalBlockEntity portal -> 4; // end gateways extend this too
			case BannerBlockEntity banner -> 4; // pole, flag and colour; layers have their own budget
			case EnchantingTableBlockEntity table -> 4; // the book
			case BeaconBlockEntity beacon -> 1 + (beacon.getBeamSections().size() - 1) / 2; // one for every two parts above it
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

	public static boolean tooManyMarkers(int shown) {
		if (!Config.vanillaCrashFixes || shown < MAX_TEST_MARKERS) return false;
		Alert.PACKET.hit(Why.MARKERS);
		return true;
	}
}
