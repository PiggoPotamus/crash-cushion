package com.crashcushion.guard;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.crashcushion.TokenBucket;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.BitStorage;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

// Smaller packet checks: positions, chat, totems and maps.
public final class PacketGuard {
	private static final double MAX_COORDINATE = 3.2e7;
	private static final double MAX_MOTION = 1000;
	private static final double SHORT_MOVE = 16;
	private static final double MAX_BLOCKS_CROSSED = 262144;

	private static final float MAX_FLAME_RATIO = 64; // an enderman, the thinnest mob, is about 5 times as tall as wide
	private static final int MAX_MOUNT_COLUMNS = 1024;

	// vanilla stops at 16, 64 and 127, this leaves room for mods that allow more
	private static final int MAX_PAINTING = 64;
	private static final float MAX_REACH = 512;
	private static final int MAX_SLIME = 127;
	private static final int MAX_MINECART_STEPS = 1024;
	private static final int LIGHT_BYTES = 2048;
	private static final int MAX_POST_EFFECTS = 16;
	private static final int MAX_TEST_MARKERS = 1024;
	private static final int MAX_PILE = 1000; // 4000 are still fine

	private static final TokenBucket CHAT = new TokenBucket();
	private static final TokenBucket NEW_MAPS = new TokenBucket();
	private static final int TOTEMS_PER_TICK = 16;
	private static int totemsThisTick;
	private static @Nullable Item banner; // any will do

	private PacketGuard() {}

	public static synchronized void reset() {
		CHAT.reset();
		NEW_MAPS.reset();
		totemsThisTick = 0;
	}

	public static void tick() {
		totemsThisTick = 0;
	}

	public static boolean badPosition(Vec3 position) {
		return badPosition(position.x, position.y, position.z);
	}

	public static boolean badPosition(double x, double y, double z) {
		return !within(x, y, z, MAX_COORDINATE);
	}

	public static boolean badMotion(Vec3 motion) {
		return !within(motion.x, motion.y, motion.z, MAX_MOTION);
	}

	// Keeps the parts of a teleport that make sense. It has to be answered either way: the server
	// ignores your movement until it is.
	public static PositionMoveRotation sanitize(PositionMoveRotation before, PositionMoveRotation after) {
		if (!Config.teleportGuard) return after;
		boolean badPosition = badPosition(after.position());
		boolean badMotion = badMotion(after.deltaMovement());
		boolean badAngle = !Float.isFinite(after.yRot()) || !Float.isFinite(after.xRot());
		if (!badPosition && !badMotion && !badAngle) return after;
		Alert.PACKET.hit();
		return new PositionMoveRotation(badPosition ? before.position() : after.position(),
			badMotion ? limitMotion(after.deltaMovement(), before.deltaMovement()) : after.deltaMovement(),
			badAngle ? before.yRot() : after.yRot(), badAngle ? before.xRot() : after.xRot());
	}

	// slower, but still in the same direction
	public static Vec3 limitMotion(Vec3 motion, Vec3 current) {
		if (!Double.isFinite(motion.x) || !Double.isFinite(motion.y) || !Double.isFinite(motion.z)) {
			return badMotion(current) ? Vec3.ZERO : current;
		}
		double longest = Math.max(Math.abs(motion.x), Math.max(Math.abs(motion.y), Math.abs(motion.z)));
		if (longest <= MAX_MOTION) return motion;
		// dividing first, so the longest side is exactly the limit and isn't limited again
		return new Vec3(motion.x / longest * MAX_MOTION, motion.y / longest * MAX_MOTION, motion.z / longest * MAX_MOTION);
	}

	public static boolean isShort(Vec3 move) {
		return within(move.x, move.y, move.z, SHORT_MOVE);
	}

	// Moving checks every block in the box around the whole path, so a long diagonal costs far more
	// than the same distance along one axis. The entity's own size is allowed on top of the limit.
	public static Vec3 limitMove(AABB box, Vec3 move) {
		Vec3 limited = limitMotion(move, Vec3.ZERO);
		double most = MAX_BLOCKS_CROSSED + crossed(box, Vec3.ZERO);
		for (int i = 0; i < 32 && crossed(box, limited) > most; i++) limited = limited.scale(0.75);
		return limited;
	}

	private static double crossed(AABB box, Vec3 move) {
		return (box.getXsize() + Math.abs(move.x) + 1) * (box.getYsize() + Math.abs(move.y) + 1) * (box.getZsize() + Math.abs(move.z) + 1);
	}

	// false for NaN too: comparing with NaN is always false
	private static boolean within(double x, double y, double z, double max) {
		return Math.abs(x) <= max && Math.abs(y) <= max && Math.abs(z) <= max;
	}

	// Runs on the network thread. A burst of a few hundred lines (/help, join messages) is fine,
	// thousands a second from command blocks are not.
	public static synchronized boolean blockChat() {
		if (!Config.chatGuard || CHAT.tryTake(Config.chatBurst, Config.chatMaxPerSecond)) return false;
		Alert.CHAT.hit();
		return true;
	}

	public static int limitViewDistance(int requested) {
		int max = Config.maxViewDistance;
		if (requested <= max) return requested;
		Alert.PACKET.hit();
		return max;
	}

	// false for normal sizes. NaN and no width at all count as too thin
	public static boolean tooThinForFire(float width, float height) {
		return Config.vanillaCrashFixes && !(height <= width * MAX_FLAME_RATIO);
	}

	public static boolean badSuggestions(Suggestions suggestions, int typed) {
		return Config.vanillaCrashFixes && (badRange(suggestions.getRange(), typed)
			|| suggestions.getList().stream().anyMatch(suggestion -> badRange(suggestion.getRange(), typed)));
	}

	private static boolean badRange(StringRange range, int typed) {
		return range.getStart() < 0 || range.getEnd() < range.getStart() || range.getEnd() > typed;
	}

	public static float limitSize(float size) {
		if (!Config.vanillaCrashFixes) return size;
		return Float.isFinite(size) ? (float) Math.clamp(size, -MAX_COORDINATE, MAX_COORDINATE) : 0;
	}

	public static int limitPainting(int blocks) {
		return Config.vanillaCrashFixes ? Math.clamp(blocks, 1, MAX_PAINTING) : blocks;
	}

	public static float limitReach(float blocks) {
		if (!Config.vanillaCrashFixes) return blocks;
		return Float.isNaN(blocks) ? 0 : Math.clamp(blocks, 0, MAX_REACH);
	}

	public static int limitSlime(int size) {
		return Config.vanillaCrashFixes ? Math.clamp(size, 1, MAX_SLIME) : size;
	}

	// The light of a chunk is used later, outside of the packet, so a bad one crashes the game
	// instead of only disconnecting. Missing parts become dark.
	public static byte[] nextLight(Iterator<byte[]> light) {
		byte[] bytes = light.hasNext() ? light.next() : new byte[0];
		if (bytes.length == LIGHT_BYTES) return bytes;
		Alert.PACKET.hit();
		return Arrays.copyOf(bytes, LIGHT_BYTES);
	}

	// Every number has to be in the chunk's list. The first one in the list replaces the others.
	public static void fixChunkNumbers(BitStorage numbers, int listed) {
		if (!Config.vanillaCrashFixes) return;
		// nothing to replace them with. An error here only disconnects
		if (listed <= 0) throw new IllegalArgumentException("Chunk without any blocks in its list");
		if (listed >= 1 << numbers.getBits()) return; // no number is that high
		boolean[] bad = new boolean[1];
		numbers.getAll(number -> {
			if (number >= listed) bad[0] = true;
		});
		if (!bad[0]) return;
		Alert.PACKET.hit();
		for (int i = 0; i < numbers.getSize(); i++) {
			if (numbers.get(i) >= listed) numbers.set(i, 0);
		}
	}

	// The client goes through the steps from the start for every position it needs. Three are normal.
	public static boolean tooManySteps(int waiting, int added) {
		if (!Config.vanillaCrashFixes || waiting + added <= MAX_MINECART_STEPS) return false;
		Alert.PACKET.hit();
		return true;
	}

	// Commands can't add the same one twice
	public static <T> List<T> limitPostEffects(List<T> effects) {
		if (!Config.vanillaCrashFixes) return effects;
		List<T> kept = effects.stream().distinct().limit(MAX_POST_EFFECTS).toList();
		if (kept.size() < effects.size()) Alert.PACKET.hit();
		return kept;
	}

	public static Item bannerFor(Item item) {
		if (!Config.vanillaCrashFixes || item instanceof BannerItem) return item;
		if (banner == null) banner = BuiltInRegistries.ITEM.stream().filter(other -> other instanceof BannerItem).findFirst().orElse(null);
		return banner == null ? item : banner;
	}

	public static boolean tooManyMarkers(int shown) {
		if (!Config.vanillaCrashFixes || shown < MAX_TEST_MARKERS) return false;
		Alert.PACKET.hit();
		return true;
	}

	// Entities that ride each other are ticked and searched one inside the other.
	public static boolean pileTooHigh(Entity rider, Entity vehicle) {
		if (!Config.vanillaCrashFixes) return false;
		int height = 1;
		for (Entity below = vehicle; below != null; below = below.getVehicle()) {
			if (++height > MAX_PILE) return stopPile();
		}
		for (List<Entity> above = rider.getPassengers(); !above.isEmpty(); above = above.stream().flatMap(entity -> entity.getPassengers().stream()).toList()) {
			if (++height > MAX_PILE) return stopPile();
		}
		return false;
	}

	private static boolean stopPile() {
		Alert.PACKET.hit();
		return true;
	}

	public static boolean badMountColumns(int columns) {
		return Config.vanillaCrashFixes && (columns < 0 || columns > MAX_MOUNT_COLUMNS);
	}

	public static boolean blockTotem() {
		if (!Config.particles || ++totemsThisTick <= TOTEMS_PER_TICK) return false;
		Alert.TOTEM.hit();
		return true;
	}

	public static boolean blockNewMap(int stored) {
		if (!Config.mapGuard) return false;
		int perSecond = Config.mapMaxNewPerSecond;
		if (stored < Config.mapMaxStored && NEW_MAPS.tryTake(perSecond, perSecond)) return false;
		Alert.MAP.hit();
		return true;
	}
}
