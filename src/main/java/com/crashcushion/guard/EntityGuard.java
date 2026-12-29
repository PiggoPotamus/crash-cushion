package com.crashcushion.guard;

import com.crashcushion.mixin.ClientPacketListenerAccessor;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.client.resources.language.I18n;
import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.crashcushion.CrashCushion;
import com.crashcushion.TokenBucket;
import com.google.common.collect.Iterables;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

// Entity spam guard. Every entity type has a cost in "points". Spawns spend points from a
// burst bucket that refills over time, and the total points loaded in the world is capped.
// Anything over budget isn't thrown away: it waits in a queue that keeps up with what the server
// says about it, and spawns as soon as there's room, nearest first. Only entities that wait longer
// than the configured time, or overflow the queue, get dropped.
// Players have their own limits, which work with the entity limits off too.
public final class EntityGuard {
	private static final int MAX_DRAW_COST = 40;
	private static final int MODEL_DRAW_COST = 3;
	private static final int ITEM_DRAW_COST = 3;
	private static final int MAP_ICONS_PER_POINT = 4;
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
	private static int nearAge;
	private static int turn;
	private static long waited; // ticks, not counting the ones where spawning was paused

	// Players over their limit. They wait for others to leave, however long that takes.
	private static final int MAX_WAITING_PLAYERS = 10_000;
	private static final int MAX_EXTRA_PLAYERS = 100;
	private static final Map<Integer, QueuedEntity> PLAYERS = new LinkedHashMap<>();

	private static final Map<Integer, ClientboundSetPassengersPacket> HELD_PASSENGERS = new LinkedHashMap<>();
	private static final Map<BlockPos, Cell> CELLS = new HashMap<>();

	private static final NearestBudget DRAWN = new NearestBudget();
	private static final NearestBudget DRAWN_PLAYERS = new NearestBudget();
	private static final int MAX_STACK_DRAWN = 64;
	private static int stackLeft = MAX_STACK_DRAWN;
	private static boolean passengersChanged;
	private static final TokenBucket BURST = new TokenBucket();
	private static double loaded;
	private static int recountIn;
	private static boolean releasing;
	private static ClientLevel lastLevel;
	private static int boltsLeft = Integer.MAX_VALUE; // until the first frame
	private static int emptyLeft = Integer.MAX_VALUE;
	private static final int LATE_BOLTS_PER_TICK = 4;
	private static int lateBolts;
	private static boolean mounted; // this tick
	private static boolean handlingPayload;
	private static double forcedThisTick;
	private static @Nullable Integer spectating; // still in the queue
	private static boolean forcedCamera;

	private EntityGuard() {}

	public static double cost(EntityType<?> type) {
		if (type == EntityTypes.PLAYER) return 0; // they have their own limit
		if (LIGHT.contains(type)) return Config.costDisplay;
		if (LARGE.contains(type)) return Config.costLarge;
		if (BOSSES.contains(type)) return Config.costBoss;
		return type.getCategory() == MobCategory.MISC ? Config.costMisc : Config.costMob;
	}

	// too big to look at every block inside it each tick
	public static boolean isHuge(AABB box) {
		return Config.entityGuard && blocksInside(box) > MAX_BLOCKS_INSIDE;
	}

	public static double blocksInside(AABB box) {
		return box.getXsize() * box.getYsize() * box.getZsize();
	}

	public static int queued() {
		return QUEUE.size() + PLAYERS.size();
	}

	// --- drawing, nearest first

	public static void newFrame() {
		DRAWN.newFrame(Config.entityDrawPoints);
		DRAWN_PLAYERS.newFrame(Config.maxPlayersDrawn);
		newPass();
	}

	public static void newPass() {
		DRAWN.newPass();
		DRAWN_PLAYERS.newPass();
		stackLeft = MAX_STACK_DRAWN;
		boltsLeft = Config.lightningPerFrame;
		emptyLeft = Config.entityDrawPoints;
	}

	public static boolean draw(Entity entity, double distanceSq) {
		if (entity instanceof Player) {
			if (isYours(entity) || DRAWN_PLAYERS.drawStrict(distanceSq, 1)) return true;
			Alert.PLAYERS.hit();
			return false;
		}
		if (!Config.entityGuard || isYours(entity)) return true;
		if (drawsNothing(entity)) return emptyLeft-- > 0; // nobody can tell, but looking at each still takes time
		if (DRAWN.draw(distanceSq, drawCost(entity))) return true;
		Alert.ENTITY_RENDER.hit();
		return false;
	}

	// You, who you spectate, what carries you and the players riding along. A server can stack thousands,
	// so only the first ones of a stack are always drawn.
	private static boolean isYours(Entity entity) {
		Minecraft mc = Minecraft.getInstance();
		if (entity instanceof LocalPlayer || entity == mc.getCameraEntity()) return true;
		Player you = mc.player;
		if (you == null || !you.isPassenger() && !you.isVehicle()) return false;
		if (entity == you.getVehicle()) return true;
		if (stackLeft <= 0) return false;
		boolean yours = entity instanceof Player ? entity.getRootVehicle() == you.getRootVehicle() : entity.isVehicle() && entity.hasIndirectPassenger(you);
		if (yours) stackLeft--;
		return yours;
	}

	private static boolean drawsNothing(Entity entity) {
		EntityType<?> type = entity.getType();
		return (type == EntityTypes.INTERACTION || type == EntityTypes.MARKER) && !entity.hasCustomName() && !entity.isOnFire();
	}

	// what's slow to draw isn't what's slow to load: an armor stand is free to keep around, but its
	// model costs as much as a pig's. Worn and held items are models too
	private static int drawCost(Entity entity) {
		int cost = (int) Math.clamp(cost(entity.getType()), 1, MAX_DRAW_COST);
		if (entity instanceof LivingEntity living) {
			cost = Math.max(cost, MODEL_DRAW_COST);
			for (EquipmentSlot slot : EquipmentSlot.VALUES) {
				if (!living.getItemBySlot(slot).isEmpty()) cost += ITEM_DRAW_COST;
			}
		} else if (entity instanceof ItemFrame frame && Config.mapGuard) {
			MapId id = frame.getFramedMapId(frame.getItem());
			MapItemSavedData map = id == null ? null : frame.level().getMapData(id);
			if (map != null) {
				var icons = Iterables.limit(map.getDecorations(), Config.mapMaxIcons);
				cost += Iterables.size(Iterables.filter(icons, MapDecoration::renderOnFrame)) / MAP_ICONS_PER_POINT;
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
		if (spectating != null && spectating == packet.getId()) spectating = null;
		forget(packet.getId());
		if (packet.getType() == EntityTypes.PLAYER) return holdPlayer(level, packet);
		if (!Config.entityGuard) return false;
		double cost = cost(packet.getType());
		if (cost <= 0) return false;

		refill();
		// a bolt is gone within a second, so it can't wait. It makes the thunder too. A few may go ahead of the queue
		boolean bolt = packet.getType() == EntityTypes.LIGHTNING_BOLT;
		if ((QUEUE.isEmpty() || bolt && lateBolts < LATE_BOLTS_PER_TICK) && fits(cost)) {
			if (!QUEUE.isEmpty()) lateBolts++;
			spend(cost);
			return false;
		}
		if (bolt || QUEUE.size() >= Config.entityMaxQueued) {
			drop(packet);
			return true;
		}
		QUEUE.put(packet.getId(), new QueuedEntity(packet, cost, waited));
		cell(packet).queued++;
		return true;
	}

	private static boolean holdPlayer(ClientLevel level, ClientboundAddEntityPacket packet) {
		if (PLAYERS.isEmpty() && roomForPlayers(level) > 0) return false;
		ClientPacketListener listener = Minecraft.getInstance().getConnection();
		PlayerInfo info = listener == null ? null : listener.getPlayerInfo(packet.getUUID());
		// the game skips one that isn't on its player list, and one with the same ID gets replaced
		if (info == null || level.getEntity(packet.getId()) instanceof Player) return false;
		Alert.PLAYERS.hit();
		if (PLAYERS.size() < MAX_WAITING_PLAYERS) PLAYERS.put(packet.getId(), new QueuedEntity(packet, 0, waited, info));
		return true;
	}

	private static int roomForPlayers(ClientLevel level) {
		return Config.maxPlayersLoaded - (level.players().size() - 1); // without you
	}

	// one you ride or spectate, but a server can make that a different one each tick
	private static boolean maySkipLine(QueuedEntity pending) {
		return pending.info == null || roomForPlayers(lastLevel) > -MAX_EXTRA_PLAYERS;
	}

	private static @Nullable QueuedEntity waiting(int id) {
		QueuedEntity entity = QUEUE.get(id);
		return entity != null ? entity : PLAYERS.get(id);
	}

	private static boolean nothingWaits() {
		return QUEUE.isEmpty() && PLAYERS.isEmpty();
	}

	// an update for an entity that's still in the queue: it spawns with that
	public static boolean holdFollowup(int id, Packet<? super ClientGamePacketListener> packet) {
		if (releasing || nothingWaits()) return false; // this runs for every entity that moves
		QueuedEntity pending = waiting(id);
		if (pending == null) return false;
		pending.update(packet);
		return true;
	}

	public static boolean holdPassengers(ClientboundSetPassengersPacket packet) {
		if (releasing) return false;
		HELD_PASSENGERS.remove(packet.getVehicle());
		if (!isWaiting(packet)) return false;
		HELD_PASSENGERS.put(packet.getVehicle(), packet);
		// the ones that are already here can get on now
		if (waiting(packet.getVehicle()) == null) return false;
		if (hasAny(packet.getPassengers(), yours())) spawnYourVehicle(); // it goes through all of them
		return true;
	}

	// The server doesn't let you walk while you ride something, so that can't wait, not even while spawning is
	// paused. One each tick, and then what carries that one, or it would be a way around the limits.
	private static void spawnYourVehicle() {
		Minecraft mc = Minecraft.getInstance();
		ClientPacketListener listener = mc.getConnection();
		if (mounted || mc.player == null || listener == null || nothingWaits() || HELD_PASSENGERS.isEmpty()) return;
		IntOpenHashSet yours = yours();
		for (ClientboundSetPassengersPacket packet : HELD_PASSENGERS.values()) {
			QueuedEntity pending = waiting(packet.getVehicle());
			if (pending == null || !hasAny(packet.getPassengers(), yours) || !maySkipLine(pending)) continue;
			mounted = true;
			spawnNow(packet.getVehicle());
			release(() -> FreezeGuard.late(listener, packet, () -> listener.handleSetEntityPassengersPacket(packet)));
			// otherwise it stays held for the others
			if (!isWaiting(packet)) HELD_PASSENGERS.remove(packet.getVehicle());
			return;
		}
	}

	// you and everything that carries you
	private static IntOpenHashSet yours() {
		IntOpenHashSet ids = new IntOpenHashSet();
		for (Entity entity = Minecraft.getInstance().player; entity != null; entity = entity.getVehicle()) ids.add(entity.getId());
		return ids;
	}

	private static boolean hasAny(int[] ids, IntOpenHashSet wanted) {
		for (int id : ids) if (wanted.contains(id)) return true;
		return false;
	}

	// You can only spectate an entity that's here, and the server says it only once. One each tick can skip the
	// line, or it would be a way around the limits.
	public static void spectate(int id) {
		spectating = null;
		if (releasing || waiting(id) == null) return;
		spectating = id;
		spawnSpectated();
	}

	private static void spawnSpectated() {
		QueuedEntity pending = waiting(spectating);
		if (pending == null || forcedCamera || !maySkipLine(pending)) return;
		if (pending.info == null && (loaded + pending.cost > Config.entityMaxLoaded || ConnectionGuard.holdEntities())) return;
		forcedCamera = true;
		spawnNow(spectating);
	}

	private static void tickSpectated(Minecraft mc) {
		forcedCamera = false;
		if (spectating == null) return;
		spawnSpectated();
		if (waiting(spectating) != null) return;
		Entity entity = mc.level.getEntity(spectating);
		if (entity != null) mc.setCameraEntity(entity);
		spectating = null;
	}

	private static void spawnNow(int id) {
		Minecraft mc = Minecraft.getInstance();
		if (releasing || lastLevel != mc.level) return;
		QueuedEntity pending = waiting(id);
		ClientPacketListener listener = mc.getConnection();
		if (pending != null && listener != null) spawn(listener, pending);
	}

	// Packets from mods are sent once and look up their entity by ID, so it has to be there by then.
	public static void payload(Runnable handle) {
		if (nothingWaits() || !CrashCushion.onClientThread()) {
			handle.run();
			return;
		}
		boolean outer = handlingPayload;
		handlingPayload = true;
		try {
			handle.run();
		} finally {
			handlingPayload = outer;
		}
	}

	// A mod can send one for every entity. That may skip the line, but not the limits.
	public static @Nullable Entity findForPayload(ClientLevel level, int id) {
		if (!handlingPayload || releasing || level != lastLevel) return null;
		QueuedEntity pending = waiting(id);
		if (pending == null || !maySkipLine(pending)) return null;
		if (pending.info == null && (loaded + pending.cost > Config.entityMaxLoaded || ConnectionGuard.holdEntities())) return null;
		if (forcedThisTick > 0 && forcedThisTick + pending.cost > Config.entityRefillPerSecond / 20) return null;
		forcedThisTick += pending.cost;
		spawnNow(id);
		return waiting(id) != null ? null : level.getEntity(id);
	}

	public static void onRespawn() {
		spectating = null;
	}

	public static void onRemove(int id) {
		if (spectating != null && spectating == id) spectating = null;
		forget(id);
		HELD_PASSENGERS.remove(id);
	}

	// --- the queue

	public static void tick(Minecraft mc) {
		useLevel(mc.level);
		ClientPacketListener listener = mc.getConnection();
		if (mc.level == null || listener == null) return;

		forcedThisTick = 0;
		lateBolts = 0;
		mounted = false;
		spawnYourVehicle();
		if (--recountIn <= 0) {
			recountIn = RECOUNT_TICKS;
			loaded = 0;
			for (Entity entity : mc.level.entitiesForRendering()) loaded += cost(entity.getType());
		}
		// Waiting for the game to catch up shouldn't count towards giving up on an entity.
		if (!ConnectionGuard.holdEntities()) waited++;
		if (!NEAR.isEmpty() && ++nearAge >= NEAR_TICKS) NEAR.clear();
		dropExpired();
		releaseEntities(listener, mc.player == null ? null : mc.player.position());
		if (mc.player != null) releasePlayers(listener, mc.level, mc.player.position());
		releasePassengers(listener);
		tickSpectated(mc);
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
		if (QUEUE.isEmpty() || Config.entityGuard && ConnectionGuard.holdEntities()) return;
		refill();
		while (!QUEUE.isEmpty()) {
			boolean oldestFirst = player == null || turn % OLDEST_EVERY == 0;
			QueuedEntity next = oldestFirst ? QUEUE.values().iterator().next() : nearest(player);
			// wait for this one even if something cheaper fits, or a dragon would never get its turn
			if (Config.entityGuard && !fits(next.cost)) return;

			turn = (turn + 1) % OLDEST_EVERY;
			spawn(listener, next);
		}
	}

	private static void spawn(ClientPacketListener listener, QueuedEntity next) {
		forget(next.spawn.getId());
		spend(next.cost);
		Runnable handle = () -> release(() -> next.packets().forEach(packet -> FreezeGuard.late(listener, packet, () -> packet.handle(listener))));
		if (next.info == null) handle.run();
		else withInfo(listener, next, handle);
	}

	// Servers often take a player off the list again right after adding it, for example for an NPC. The game needs
	// the entry when it adds the player, and the player keeps it for its skin.
	private static void withInfo(ClientPacketListener listener, QueuedEntity next, Runnable handle) {
		var list = ((ClientPacketListenerAccessor) listener).crashcushion$playerInfo();
		boolean gone = list.putIfAbsent(next.spawn.getUUID(), next.info) == null;
		try {
			handle.run();
			if (gone && listener.getLevel().getEntity(next.spawn.getId()) instanceof AbstractClientPlayer player) player.getSkin();
		} finally {
			if (gone) list.remove(next.spawn.getUUID());
		}
	}

	private static void releasePlayers(ClientPacketListener listener, ClientLevel level, Vec3 eye) {
		if (PLAYERS.isEmpty()) return;
		int room = roomForPlayers(level);
		if (room <= 0) return;
		PLAYERS.values().stream().sorted(Comparator.comparingDouble(player -> player.position().distanceToSqr(eye)))
			.limit(room).toList().forEach(player -> spawn(listener, player));
	}

	private static QueuedEntity nearest(Vec3 player) {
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
		nearAge = 0;
	}

	private static void releasePassengers(ClientPacketListener listener) {
		// Nothing can become ready until a vehicle or passenger leaves the spawn queue.
		if (!passengersChanged) return;
		passengersChanged = false;
		HELD_PASSENGERS.values().removeIf(packet -> {
			if (isWaiting(packet)) return false;
			release(() -> FreezeGuard.late(listener, packet, () -> listener.handleSetEntityPassengersPacket(packet)));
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
		if (nothingWaits()) return false;
		if (waiting(packet.getVehicle()) != null) return true;
		for (int id : packet.getPassengers()) {
			if (waiting(id) != null) return true;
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
			if (QUEUE.isEmpty()) NEAR.clear();
			unmark(pending.spawn);
		} else if (PLAYERS.remove(id) != null) {
			passengersChanged = true;
		}
	}

	private static void drop(ClientboundAddEntityPacket packet) {
		Alert.ENTITIES_DROPPED.hit();
		if (!Config.entityHighlight) return;
		Cell cell = cell(packet);
		cell.dropped++;
		cell.droppedUntil = System.currentTimeMillis() + DROPPED_SHOW_MS;
	}

	public static void clearLevel() {
		useLevel(null);
	}

	private static void useLevel(@Nullable ClientLevel level) {
		if (lastLevel == level) return;
		lastLevel = level;
		loaded = 0;
		QUEUE.clear();
		PLAYERS.clear();
		NEAR.clear();
		waited = turn = nearAge = 0;
		forcedCamera = mounted = false;
		forcedThisTick = lateBolts = 0;
		HELD_PASSENGERS.clear();
		spectating = null;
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
