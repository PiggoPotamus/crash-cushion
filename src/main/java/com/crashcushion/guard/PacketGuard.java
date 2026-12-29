package com.crashcushion.guard;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.crashcushion.TokenBucket;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestions;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundSetBeaconPacket;
import net.minecraft.util.BitStorage;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

// Smaller packet checks: positions, chat, totems and maps.
public final class PacketGuard {
	private static final double MAX_COORDINATE = 3.2e7;
	private static final double MAX_MOTION = 1000;
	private static final double MAX_BLOCKS_CROSSED = 16384;
	private static final int MAX_STEP_WORK = 32768;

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
	private static final int MAX_RIDERS = 2000; // big display models have around a thousand. 5000 take 700 ms a tick

	private static final TokenBucket CHAT = new TokenBucket();
	private static final TokenBucket NEW_MAPS = new TokenBucket();
	private static final TokenBucket CHAT_LOG = new TokenBucket();
	private static final int LOGGED_LETTERS = 1_000_000;
	private static final int LOGGED_PER_SECOND = 10_000; // 36 MB an hour, a full chat is about 5000 letters
	private static final TokenBucket CHAT_LETTERS = new TokenBucket();
	private static final int LETTERS_AT_ONCE = 500_000; // 100 full chats
	private static final int LETTERS_PER_SECOND = 100_000;
	private static final int TOTEMS_PER_TICK = 16;
	private static int totemsThisTick;
	private static @Nullable Item banner; // any will do

	private PacketGuard() {}

	public static synchronized void reset() {
		CHAT.reset();
		NEW_MAPS.reset();
		CHAT_LETTERS.reset();
		totemsThisTick = 0;
	}

	public static void tick() {
		totemsThisTick = 0;
	}

	// A click on a text can make the game send these, and then you're disconnected: they don't fit, or the server can't read them.
	public static boolean refused(Packet<?> packet) {
		boolean refused = packet instanceof ServerboundChatCommandPacket command ? command.command().length() > FriendlyByteBuf.MAX_STRING_LENGTH
			: packet instanceof ServerboundSetBeaconPacket beacon ? beaconTooWeak(beacon)
			: packet instanceof ServerboundCustomClickActionPacket click && !readable(click);
		if (refused) Alert.PACKET.hit();
		return refused;
	}

	// The screen lets you take effects from before the beacon lost its base, and the server disconnects you for it.
	private static boolean beaconTooWeak(ServerboundSetBeaconPacket packet) {
		Player you = Minecraft.getInstance().player;
		return you != null && you.containerMenu instanceof BeaconMenu menu
			&& !BeaconBlockEntity.validateEffects(packet.primary().orElse(null), packet.secondary().orElse(null), menu.getLevels());
	}

	private static boolean readable(ServerboundCustomClickActionPacket click) {
		ByteBuf bytes = Unpooled.buffer();
		try {
			ServerboundCustomClickActionPacket.STREAM_CODEC.encode(bytes, click);
			ServerboundCustomClickActionPacket.STREAM_CODEC.decode(bytes);
			return true;
		} catch (RuntimeException e) {
			return false;
		} finally {
			bytes.release();
		}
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

	// Moving checks every block in the box around the whole path, so a long diagonal costs far more
	// than the same distance along one axis. The entity's own size is allowed on top of the limit.
	public static Vec3 limitMove(AABB box, Vec3 move, float stepHeight) {
		Vec3 limited = limitMotion(move, Vec3.ZERO);
		box = box.expandTowards(0, stepHeight, 0); // it looks that far up too
		double most = MAX_BLOCKS_CROSSED + crossed(box, Vec3.ZERO);
		for (int i = 0; i < 32 && crossed(box, limited) > most; i++) limited = limited.scale(0.75);
		return limited;
	}

	// Climbing tries the whole move again for each height of a block nearby. The lowest one that works is used.
	public static float[] limitSteps(float[] heights, int blocks) {
		if ((long) heights.length * blocks <= MAX_STEP_WORK) return heights;
		return Arrays.copyOf(heights, Math.min(heights.length, Math.max(1, MAX_STEP_WORK / blocks)));
	}

	public static double crossed(AABB box, Vec3 move) {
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

	// Splitting a message into lines takes longer the longer it is, and 200 full ones a second are too much.
	static int chatLettersLeft() {
		if (!Config.chatGuard) return Integer.MAX_VALUE;
		CHAT_LETTERS.refill(LETTERS_AT_ONCE, LETTERS_PER_SECOND);
		return (int) CHAT_LETTERS.available();
	}

	static void takeChatLetters(int letters) {
		CHAT_LETTERS.take(letters);
	}

	// Every message is also written to the log file, whole. At the chat limit that's 36 GB an hour.
	public static boolean skipLog(int letters) {
		if (!Config.chatGuard) return false;
		CHAT_LOG.refill(LOGGED_LETTERS, LOGGED_PER_SECOND);
		if (CHAT_LOG.available() < letters) return true;
		CHAT_LOG.take(letters);
		return false;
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
		if (!maybeAbove(numbers.getRaw(), numbers.getBits(), listed)) return;
		boolean bad = false;
		for (int i = 0; i < numbers.getSize(); i++) {
			if (numbers.get(i) < listed) continue;
			numbers.set(i, 0);
			bad = true;
		}
		if (bad) Alert.PACKET.hit();
	}

	// Checks all the numbers in one long at once, since this runs for every part of every chunk. Can be
	// wrong about the unused end of the last long, so true only means it's worth a closer look.
	static boolean maybeAbove(long[] raw, int bits, int listed) {
		long ones = 0;
		for (int i = 0; i + bits <= 64; i += bits) ones |= 1L << i;
		int half = 1 << bits - 1;
		long top = ones * half;
		long low = ones * (half - 1);
		// Adding this to the lower bits reaches the top bit exactly when they are too high.
		boolean highList = listed > half;
		long add = ones * (highList ? 2 * half - listed : half - listed);
		long found = 0;
		for (long numbers : raw) {
			long over = (numbers & low) + add;
			found |= highList ? over & numbers : over | numbers;
		}
		return (found & top) != 0;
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
		// each one looks for itself in the list of all of them. You and what carries you still get on
		Player you = Minecraft.getInstance().player;
		if (vehicle.getPassengers().size() >= MAX_RIDERS && (you == null || you.getRootVehicle() != rider)) return stopPile();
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

	public static boolean takeNewMap(int stored) {
		int perSecond = Config.mapMaxNewPerSecond;
		return !Config.mapGuard || stored < Config.mapMaxStored && NEW_MAPS.tryTake(perSecond, perSecond);
	}
}
