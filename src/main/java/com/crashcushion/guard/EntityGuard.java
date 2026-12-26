package com.crashcushion.guard;

import net.minecraft.client.resources.language.I18n;
import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.crashcushion.TokenBucket;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

// Entity spam guard. Every entity type has a cost in "points". Spawns spend points from a
// burst bucket that refills over time, and the total points loaded in the world is capped.
// Anything over budget isn't thrown away: it waits in a queue that keeps up with what the server
// says about it, and spawns as soon as there's room, nearest first. Only entities that wait longer
// than the configured time, or overflow the queue, get dropped.
public final class EntityGuard {
	private static final int MAX_DRAW_COST = 40;
	private static final int MODEL_DRAW_COST = 3;
	private static final int DISPLAY_DRAW_COST = 2;
	private static final int ITEM_DRAW_COST = 3;
	private static final double MAX_BLOCKS_INSIDE = 32768;
	private static final int MAX_HIGHLIGHT_CELLS = 2048;
	private static final int MAX_HIGHLIGHT_LABELS = 64;
	private static final long DROPPED_SHOW_MS = 15_000;
	private static final int RECOUNT_TICKS = 20;

	private static final int QUEUED_COLOR = ARGB.color(255, 255, 210, 0);
	private static final int DROPPED_COLOR = ARGB.color(255, 255, 60, 60);

	private static final Set<EntityType<?>> LIGHT = Set.of(EntityTypes.TEXT_DISPLAY, EntityTypes.BLOCK_DISPLAY,
		EntityTypes.ITEM_DISPLAY, EntityTypes.MARKER, EntityTypes.INTERACTION);
	private static final Set<EntityType<?>> LARGE = Set.of(EntityTypes.GHAST, EntityTypes.HAPPY_GHAST, EntityTypes.GIANT,
		EntityTypes.WARDEN, EntityTypes.ELDER_GUARDIAN, EntityTypes.RAVAGER, EntityTypes.SNIFFER,
		EntityTypes.END_CRYSTAL, EntityTypes.LIGHTNING_BOLT);
	private static final Set<EntityType<?>> BOSSES = Set.of(EntityTypes.ENDER_DRAGON, EntityTypes.WITHER);

	// what's waiting or was dropped in one block, for the highlight boxes
	private static final class Cell {
		private int queued;
		private int dropped;
		private long droppedUntil;
	}

	private static final Map<Integer, QueuedEntity> QUEUE = new LinkedHashMap<>(); // oldest first

	// the nearest ones, picked again now and then because everything moves
	private static final int NEAR_BATCH = 1024;
	private static final int NEAR_TICKS = 10;
	private static final int OLDEST_EVERY = 4; // so a pile next to you can't hold back the rest forever
	private static final ArrayDeque<QueuedEntity> NEAR = new ArrayDeque<>();
	private static long nearPicked;
	private static int turn;
	private static long waited; // ticks, not counting the ones where spawning was paused

	private static final Map<Integer, ClientboundSetPassengersPacket> HELD_PASSENGERS = new LinkedHashMap<>();
	private static final Map<BlockPos, Cell> CELLS = new HashMap<>();

	private static final NearestBudget DRAWN = new NearestBudget();
	private static boolean passengersChanged;
	private static final TokenBucket BURST = new TokenBucket();
	private static double loaded;
	private static int recountIn;
	private static boolean releasing;
	private static ClientLevel lastLevel;
	private static int boltsLeft;

	private EntityGuard() {}

	public static double cost(EntityType<?> type) {
		if (type == EntityTypes.PLAYER) return 0; // never hold back players
		if (LIGHT.contains(type)) return Config.costDisplay;
		if (LARGE.contains(type)) return Config.costLarge;
		if (BOSSES.contains(type)) return Config.costBoss;
		return type.getCategory() == MobCategory.MISC ? Config.costMisc : Config.costMob;
	}

	// too big to look at every block inside it each tick
	public static boolean isHuge(AABB box) {
		return Config.entityGuard && box.getXsize() * box.getYsize() * box.getZsize() > MAX_BLOCKS_INSIDE;
	}

	public static int queued() {
		return QUEUE.size();
	}

	// --- drawing, nearest first

	public static void newFrame() {
		DRAWN.newFrame(Config.entityDrawPoints);
		boltsLeft = Config.lightningPerFrame;
	}

	public static void newPass() {
		DRAWN.newPass();
	}

	public static boolean draw(Entity entity, double distanceSq) {
		if (!Config.entityGuard) return true;
		if (DRAWN.draw(distanceSq, drawCost(entity))) return true;
		Alert.ENTITY_RENDER.hit();
		return false;
	}

	// what's slow to draw isn't what's slow to load: an armor stand is free to keep around, but its
	// model costs as much as a pig's. Worn and held items are models too
	private static int drawCost(Entity entity) {
		int cost = (int) Math.clamp(cost(entity.getType()), 1, MAX_DRAW_COST);
		if (entity instanceof Display && !(entity instanceof Display.TextDisplay)) return Math.max(cost, DISPLAY_DRAW_COST);
		if (entity instanceof LivingEntity living) {
			cost = Math.max(cost, MODEL_DRAW_COST);
			for (EquipmentSlot slot : EquipmentSlot.VALUES) {
				if (!living.getItemBySlot(slot).isEmpty()) cost += ITEM_DRAW_COST;
			}
		}
		return cost;
	}

	// lightning has its own limit, which works with the entity limits off too
	public static boolean drawBolt() {
		return boltsLeft-- > 0;
	}

	// --- packets. true = we took it, so vanilla shouldn't handle it now

	public static boolean holdSpawn(ClientLevel level, ClientboundAddEntityPacket packet) {
		if (releasing) return false;
		useLevel(level);
		// An ID can be reused for a player or another entity that skips the queue.
		if (!QUEUE.isEmpty()) forget(packet.getId());
		if (!Config.entityGuard) return false;
		double cost = cost(packet.getType());
		if (cost <= 0) return false;

		refill();
		if (QUEUE.isEmpty() && fits(cost)) {
			spend(cost);
			return false;
		}
		// a bolt is gone within a second, so a late one is pointless and only holds up real entities
		if (packet.getType() == EntityTypes.LIGHTNING_BOLT || QUEUE.size() >= Config.entityMaxQueued) {
			drop(packet);
			return true;
		}
		QUEUE.put(packet.getId(), new QueuedEntity(packet, cost, waited));
		cell(packet).queued++;
		return true;
	}

	// an update for an entity that's still in the queue: it spawns with that
	public static boolean holdFollowup(int id, Packet<? super ClientGamePacketListener> packet) {
		if (releasing || QUEUE.isEmpty()) return false; // this runs for every entity that moves
		QueuedEntity pending = QUEUE.get(id);
		if (pending == null) return false;
		pending.update(packet);
		return true;
	}

	public static boolean holdPassengers(ClientboundSetPassengersPacket packet) {
		if (releasing) return false;
		HELD_PASSENGERS.remove(packet.getVehicle());
		if (!isWaiting(packet)) return false;
		HELD_PASSENGERS.put(packet.getVehicle(), packet);
		return true;
	}

	public static void onRemove(int id) {
		forget(id);
		HELD_PASSENGERS.remove(id);
	}

	// --- the queue

	public static void tick(Minecraft mc) {
		useLevel(mc.level);
		ClientPacketListener listener = mc.getConnection();
		if (mc.level == null || listener == null) return;

		if (--recountIn <= 0) {
			recountIn = RECOUNT_TICKS;
			loaded = 0;
			for (Entity entity : mc.level.entitiesForRendering()) loaded += cost(entity.getType());
		}
		// Waiting for the game to catch up shouldn't count towards giving up on an entity.
		if (!ConnectionGuard.holdEntities()) waited++;
		dropExpired();
		releaseEntities(listener, mc.player == null ? null : mc.player.position());
		releasePassengers(listener);
		if (!CELLS.isEmpty()) updateHighlights();
	}

	private static void dropExpired() {
		if (!Config.entityGuard) return;
		long tooOld = waited - Config.entityMaxWaitSeconds * 20L;
		while (!QUEUE.isEmpty()) {
			QueuedEntity oldest = QUEUE.values().iterator().next();
			if (oldest.since >= tooOld) return;
			forget(oldest.spawn.getId());
			drop(oldest.spawn);
		}
	}

	private static void releaseEntities(ClientPacketListener listener, @Nullable Vec3 player) {
		if (QUEUE.isEmpty()) return;
		refill();
		while (!QUEUE.isEmpty()) {
			boolean oldestFirst = player == null || turn % OLDEST_EVERY == 0;
			QueuedEntity next = oldestFirst ? QUEUE.values().iterator().next() : nearest(player);
			// wait for this one even if something cheaper fits, or a dragon would never get its turn
			if (Config.entityGuard && !fits(next.cost)) return;

			turn = (turn + 1) % OLDEST_EVERY;
			forget(next.spawn.getId());
			spend(next.cost);
			release(() -> next.packets().forEach(packet -> packet.handle(listener)));
		}
	}

	private static QueuedEntity nearest(Vec3 player) {
		if (waited - nearPicked >= NEAR_TICKS) NEAR.clear();
		while (true) {
			if (NEAR.isEmpty()) pickNearest(player);
			QueuedEntity next = NEAR.peekFirst();
			if (QUEUE.get(next.spawn.getId()) == next) return next;
			NEAR.pollFirst();
		}
	}

	// one pass over the queue, keeping the closest few instead of sorting all of it
	private static void pickNearest(Vec3 player) {
		record Near(double distance, QueuedEntity entity) {}
		PriorityQueue<Near> farthestFirst = new PriorityQueue<>((a, b) -> Double.compare(b.distance, a.distance));
		for (QueuedEntity entity : QUEUE.values()) {
			double distance = entity.position().distanceToSqr(player);
			if (farthestFirst.size() == NEAR_BATCH) {
				if (distance >= farthestFirst.peek().distance) continue;
				farthestFirst.poll();
			}
			farthestFirst.add(new Near(distance, entity));
		}
		while (!farthestFirst.isEmpty()) NEAR.addFirst(farthestFirst.poll().entity);
		nearPicked = waited;
	}

	private static void releasePassengers(ClientPacketListener listener) {
		// Nothing can become ready until a vehicle or passenger leaves the spawn queue.
		if (!passengersChanged) return;
		passengersChanged = false;
		HELD_PASSENGERS.values().removeIf(packet -> {
			if (isWaiting(packet)) return false;
			release(() -> listener.handleSetEntityPassengersPacket(packet));
			return true;
		});
	}

	// hands packets to vanilla without this guard catching them again
	private static void release(Runnable handle) {
		releasing = true;
		try {
			handle.run();
		} finally {
			releasing = false;
		}
	}

	private static boolean isWaiting(ClientboundSetPassengersPacket packet) {
		if (QUEUE.isEmpty()) return false;
		if (QUEUE.containsKey(packet.getVehicle())) return true;
		for (int id : packet.getPassengers()) {
			if (QUEUE.containsKey(id)) return true;
		}
		return false;
	}

	private static void refill() {
		BURST.refill(Config.entityBurst, Config.entityRefillPerSecond);
	}

	private static boolean fits(double cost) {
		return BURST.available() >= Math.min(cost, Config.entityBurst) && loaded + cost <= Config.entityMaxLoaded && !ConnectionGuard.holdEntities();
	}

	private static void spend(double cost) {
		BURST.take(cost);
		loaded += cost;
	}

	private static void forget(int id) {
		QueuedEntity pending = QUEUE.remove(id);
		if (pending != null) {
			passengersChanged = true;
			unmark(pending.spawn);
		}
	}

	private static void drop(ClientboundAddEntityPacket packet) {
		Alert.ENTITIES_DROPPED.hit();
		if (!Config.entityHighlight) return;
		Cell cell = cell(packet);
		cell.dropped++;
		cell.droppedUntil = System.currentTimeMillis() + DROPPED_SHOW_MS;
	}

	private static void useLevel(ClientLevel level) {
		if (lastLevel == level) return;
		lastLevel = level;
		loaded = 0;
		QUEUE.clear();
		NEAR.clear();
		nearPicked = waited = turn = 0;
		HELD_PASSENGERS.clear();
		passengersChanged = false;
		CELLS.clear();
		BURST.reset();
		recountIn = 0;
	}

	// --- highlight boxes

	private static BlockPos blockOf(ClientboundAddEntityPacket packet) {
		return BlockPos.containing(packet.getX(), packet.getY(), packet.getZ());
	}

	private static Cell cell(ClientboundAddEntityPacket packet) {
		return CELLS.computeIfAbsent(blockOf(packet), pos -> new Cell());
	}

	private static void unmark(ClientboundAddEntityPacket packet) {
		Cell cell = CELLS.get(blockOf(packet));
		if (cell != null && cell.queued > 0) cell.queued--;
	}

	private static void updateHighlights() {
		long now = System.currentTimeMillis();
		CELLS.values().removeIf(cell -> cell.queued <= 0 && cell.droppedUntil <= now);
		if (!Config.entityHighlight) return;
		int drawn = 0;
		for (Map.Entry<BlockPos, Cell> entry : CELLS.entrySet()) {
			if (drawn == MAX_HIGHLIGHT_CELLS) return;
			drawHighlight(entry.getKey(), entry.getValue(), entry.getValue().droppedUntil > now, drawn < MAX_HIGHLIGHT_LABELS);
			drawn++;
		}
	}

	private static void drawHighlight(BlockPos pos, Cell cell, boolean dropped, boolean label) {
		int color = dropped ? DROPPED_COLOR : QUEUED_COLOR;
		Gizmos.cuboid(new AABB(pos).inflate(0.05), GizmoStyle.strokeAndFill(color, 1.5F, ARGB.color(20, color)));
		if (!label) return;
		List<String> parts = new ArrayList<>();
		if (dropped) parts.add(I18n.get("crashcushion.dropped", cell.dropped));
		if (cell.queued > 0) parts.add(I18n.get("crashcushion.queued", cell.queued));
		Gizmos.billboardText(String.join(", ", parts), Vec3.atLowerCornerWithOffset(pos, 0.5, 1.3, 0.5), TextGizmo.Style.forColor(color).withScale(0.4F));
	}
}
