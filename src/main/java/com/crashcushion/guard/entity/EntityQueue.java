package com.crashcushion.guard.entity;

import com.crashcushion.CrashCushion;
import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.TokenBucket;
import com.crashcushion.guard.network.ConnectionGuard;
import com.crashcushion.guard.recover.FreezeGuard;
import com.crashcushion.mixin.network.ClientPacketListenerAccessor;
import com.google.common.collect.Comparators;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

// Spawns spend points from a burst bucket that refills over time, and the total points loaded in the world is
// capped. Anything over that waits in a queue that keeps up with what the server says about it, and spawns as soon
// as there's room, nearest first. Ones that wait too long or don't fit in the queue are dropped, and so is lightning.
public final class EntityQueue {
	private static final int RECOUNT_TICKS = 20;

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
	private static boolean passengersChanged;
	private static final TokenBucket BURST = new TokenBucket();
	private static double loaded;
	private static int recountIn;
	// the version of the settings when this was last done
	private static int counted;
	private static int freed = Config.version;
	private static @Nullable Why heldBy; // what the next one in the queue waits for
	private static boolean releasing;
	private static ClientLevel lastLevel;
	private static final int LATE_BOLTS_PER_TICK = 4;
	private static int lateBolts;
	private static boolean mounted; // this tick
	private static boolean handlingPayload;
	private static double forcedThisTick;
	private static @Nullable Integer spectating; // still in the queue
	private static boolean forcedCamera;

	private EntityQueue() {}

	public static int queued() {
		return QUEUE.size() + PLAYERS.size();
	}

	// True in these: it waits here or was dropped, so vanilla shouldn't handle it now.

	public static boolean holdSpawn(ClientLevel level, ClientboundAddEntityPacket packet) {
		if (releasing) return false;
		useLevel(level);
		// An ID can be reused for a player or another entity that skips the queue.
		onRemove(packet.getId());
		if (packet.getType() == EntityTypes.PLAYER) return holdPlayer(level, packet);
		if (!Config.entityGuard) return false;
		double cost = EntityGuard.cost(packet.getType());
		if (cost <= 0) return false;

		if (counted != Config.version) recount(level);
		refill();
		// a bolt is gone within a second, so it can't wait. It makes the thunder too. A few may go ahead of the queue
		boolean bolt = packet.getType() == EntityTypes.LIGHTNING_BOLT;
		if ((QUEUE.isEmpty() || bolt && lateBolts < LATE_BOLTS_PER_TICK) && fits(cost)) {
			if (!QUEUE.isEmpty()) lateBolts++;
			spend(cost);
			return false;
		}
		level.removeEntity(packet.getId(), Entity.RemovalReason.DISCARDED); // the game does this too when it spawns
		if (bolt || QUEUE.size() >= Config.entityMaxQueued) {
			drop(BlockPos.containing(packet.getX(), packet.getY(), packet.getZ()), bolt ? waitingFor(cost) : Why.ENTITIES_WAITING);
			return true;
		}
		QueuedEntity entity = new QueuedEntity(packet, waited);
		QUEUE.put(packet.getId(), entity);
		QueueHighlight.addQueued(entity.box);
		return true;
	}

	private static boolean holdPlayer(ClientLevel level, ClientboundAddEntityPacket packet) {
		if (PLAYERS.isEmpty() && roomForPlayers(level) > 0) return false;
		ClientPacketListener listener = Minecraft.getInstance().getConnection();
		PlayerInfo info = listener == null ? null : listener.getPlayerInfo(packet.getUUID());
		// the game skips one that isn't on its player list, and one with the same ID gets replaced
		if (info == null || level.getEntity(packet.getId()) instanceof Player) return false;
		level.removeEntity(packet.getId(), Entity.RemovalReason.DISCARDED);
		Alert.PLAYERS.hit(Why.PLAYERS_LOADED);
		if (PLAYERS.size() < MAX_WAITING_PLAYERS) PLAYERS.put(packet.getId(), new QueuedEntity(packet, waited, info));
		return true;
	}

	private static int roomForPlayers(ClientLevel level) {
		return Config.maxPlayersLoaded - (level.players().size() - 1); // without you
	}

	// one you ride or spectate, but a server can make that a different one each tick
	private static boolean maySkipLine(QueuedEntity pending) {
		return pending.info == null || roomForPlayers(lastLevel) > -MAX_EXTRA_PLAYERS;
	}

	// the limits that count for those too. Players have their own
	private static boolean noRoom(QueuedEntity pending) {
		return pending.info == null && (loaded + pending.cost() > Config.entityMaxLoaded || ConnectionGuard.holdEntities());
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
		if (pending.info == null) moveBox(pending);
		return true;
	}

	public static boolean holdPassengers(ClientboundSetPassengersPacket packet) {
		if (releasing) return false;
		HELD_PASSENGERS.remove(packet.getVehicle());
		if (packet.getPassengers().length > MoveGuard.MAX_RIDERS || !isWaiting(packet)) return false;
		boolean vehicleWaits = waiting(packet.getVehicle()) != null;
		// the game ignores these too, and keeping them would fill your memory
		if (!vehicleWaits && lastLevel.getEntity(packet.getVehicle()) == null) return false;
		HELD_PASSENGERS.put(packet.getVehicle(), packet);
		// the ones that are already here can get on now
		if (!vehicleWaits) return false;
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
			mount(listener, packet);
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
		if (pending == null || forcedCamera || !maySkipLine(pending) || noRoom(pending)) return;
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
		if (pending == null || !maySkipLine(pending) || noRoom(pending)) return null;
		if (forcedThisTick > 0 && forcedThisTick + pending.cost() > Config.entityRefillPerSecond / 20) return null;
		forcedThisTick += pending.cost();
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

	public static void tick(Minecraft mc) {
		useLevel(mc.level);
		ClientPacketListener listener = mc.getConnection();
		if (mc.level == null || listener == null) return;

		forcedThisTick = 0;
		lateBolts = 0;
		mounted = false;
		spawnYourVehicle();
		if (--recountIn <= 0 || counted != Config.version) recount(mc.level);
		// Waiting for the game to catch up shouldn't count towards giving up on an entity.
		if (!ConnectionGuard.holdEntities()) waited++;
		if (!NEAR.isEmpty() && ++nearAge >= NEAR_TICKS) NEAR.clear();
		releaseFree(listener);
		dropExpired();
		releaseEntities(listener, mc.player == null ? null : mc.player.position());
		if (mc.player != null) releasePlayers(listener, mc.level, mc.player.position());
		releasePassengers(listener);
		tickSpectated(mc);
		QueueHighlight.draw(mc.level);
	}

	// also right after a setting was changed, since the costs are settings too
	private static void recount(ClientLevel level) {
		recountIn = RECOUNT_TICKS;
		counted = Config.version;
		loaded = 0;
		for (Entity entity : level.entitiesForRendering()) loaded += EntityGuard.cost(entity.getType());
	}

	private static void dropExpired() {
		if (!Config.entityGuard) return;
		long tooOld = waited - Config.entityMaxWaitSeconds * 20L;
		while (!QUEUE.isEmpty()) {
			QueuedEntity oldest = QUEUE.values().iterator().next();
			if (oldest.since >= tooOld) return;
			forget(oldest.spawn.getId());
			drop(oldest.box, Why.ENTITY_WAITED);
		}
	}

	// ones that never have to wait after the settings were changed
	private static void releaseFree(ClientPacketListener listener) {
		if (freed == Config.version) return;
		freed = Config.version;
		for (QueuedEntity entity : List.copyOf(QUEUE.values())) {
			if (entity.cost() <= 0) spawn(listener, entity);
		}
	}

	private static void releaseEntities(ClientPacketListener listener, @Nullable Vec3 player) {
		if (QUEUE.isEmpty() || Config.entityGuard && ConnectionGuard.holdEntities()) return;
		refill();
		while (!QUEUE.isEmpty()) {
			boolean oldestFirst = player == null || turn % OLDEST_EVERY == 0;
			QueuedEntity next = oldestFirst ? QUEUE.values().iterator().next() : nearest(player);
			// wait for this one even if something cheaper fits, or a dragon would never get its turn
			if (Config.entityGuard && !fits(next.cost())) {
				heldBy = waitingFor(next.cost());
				if (next.cost() <= Config.entityMaxLoaded || QUEUE.size() == 1) return;
				forget(next.spawn.getId()); // it never fits, and the others can't wait for that
				drop(next.box, Why.ENTITIES_LOADED);
				continue;
			}

			turn = (turn + 1) % OLDEST_EVERY;
			spawn(listener, next);
		}
	}

	private static void spawn(ClientPacketListener listener, QueuedEntity next) {
		forget(next.spawn.getId());
		spend(next.cost());
		Runnable handle = () -> release(() -> next.packets().forEach(packet ->
			FreezeGuard.late(listener, packet, () -> packet.handle(listener))));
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
		Comparator<QueuedEntity> byDistance = Comparator.comparingDouble(player -> player.position().distanceToSqr(eye));
		PLAYERS.values().stream().collect(Comparators.least(room, byDistance)).forEach(player -> spawn(listener, player));
	}

	private static QueuedEntity nearest(Vec3 player) {
		while (true) {
			if (NEAR.isEmpty()) pickNearest(player);
			QueuedEntity next = NEAR.peekFirst();
			if (QUEUE.get(next.spawn.getId()) == next) return next;
			NEAR.pollFirst();
		}
	}

	// doesn't sort the whole queue, it can have 100000 in it
	private static void pickNearest(Vec3 player) {
		Comparator<QueuedEntity> byDistance = Comparator.comparingDouble(entity -> entity.position().distanceToSqr(player));
		NEAR.addAll(QUEUE.values().stream().collect(Comparators.least(NEAR_BATCH, byDistance)));
		nearAge = 0;
	}

	private static void releasePassengers(ClientPacketListener listener) {
		// Nothing can become ready until a vehicle or passenger leaves the spawn queue.
		if (!passengersChanged) return;
		passengersChanged = false;
		HELD_PASSENGERS.values().removeIf(packet -> {
			if (isWaiting(packet)) return false;
			mount(listener, packet);
			return true;
		});
	}

	private static void mount(ClientPacketListener listener, ClientboundSetPassengersPacket packet) {
		release(() -> FreezeGuard.late(listener, packet, () -> listener.handleSetEntityPassengersPacket(packet)));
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
		return BURST.available() >= Math.min(cost, Config.entityBurst) && loaded + cost <= Config.entityMaxLoaded
			&& !ConnectionGuard.holdEntities();
	}

	private static Why waitingFor(double cost) {
		if (ConnectionGuard.holdEntities()) return Why.LOW_FPS;
		return loaded + cost > Config.entityMaxLoaded ? Why.ENTITIES_LOADED : Why.ENTITIES_PER_SECOND;
	}

	// what holds up the ones that are waiting
	public static Why waitingFor() {
		if (QUEUE.isEmpty()) return Why.PLAYERS_LOADED;
		return ConnectionGuard.holdEntities() ? Why.LOW_FPS : heldBy != null ? heldBy : waitingFor(QUEUE.values().iterator().next().cost());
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
			QueueHighlight.removeQueued(pending.box);
		} else if (PLAYERS.remove(id) != null) {
			passengersChanged = true;
		}
	}

	private static void drop(BlockPos pos, Why why) {
		Alert.ENTITIES_DROPPED.hit(why);
		QueueHighlight.addDropped(pos);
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
		heldBy = null;
		passengersChanged = false;
		QueueHighlight.clear();
		BURST.reset();
		recountIn = 0;
	}

	private static void moveBox(QueuedEntity entity) {
		BlockPos now = BlockPos.containing(entity.position());
		if (now.equals(entity.box)) return;
		QueueHighlight.removeQueued(entity.box);
		entity.box = now;
		QueueHighlight.addQueued(now);
	}
}
