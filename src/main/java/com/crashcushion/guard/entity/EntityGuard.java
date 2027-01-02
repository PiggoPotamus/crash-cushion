package com.crashcushion.guard.entity;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.NearestBudget;
import com.google.common.collect.Iterables;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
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

// Entity spam guard. Every entity type has a cost in "points". EntityQueue limits how many can be loaded,
// and this limits how many are drawn. Players have their own limits, which work with the entity limits off too.
public final class EntityGuard {
	private static final int MAX_DRAW_COST = 40;
	private static final int MODEL_DRAW_COST = 3;
	private static final int ITEM_DRAW_COST = 3;
	private static final int MAP_ICONS_PER_POINT = 4;
	private static final double MAX_BLOCKS_INSIDE = 32768;

	private static final Set<EntityType<?>> LIGHT = Set.of(EntityTypes.TEXT_DISPLAY, EntityTypes.BLOCK_DISPLAY,
		EntityTypes.ITEM_DISPLAY, EntityTypes.MARKER, EntityTypes.INTERACTION);
	private static final Set<EntityType<?>> LARGE = Set.of(EntityTypes.GHAST, EntityTypes.HAPPY_GHAST, EntityTypes.GIANT,
		EntityTypes.WARDEN, EntityTypes.ELDER_GUARDIAN, EntityTypes.RAVAGER, EntityTypes.SNIFFER,
		EntityTypes.END_CRYSTAL, EntityTypes.LIGHTNING_BOLT);
	private static final Set<EntityType<?>> BOSSES = Set.of(EntityTypes.ENDER_DRAGON, EntityTypes.WITHER);

	private static final NearestBudget DRAWN = new NearestBudget();
	private static final NearestBudget DRAWN_PLAYERS = new NearestBudget();
	private static final int MAX_STACK_DRAWN = 64;
	private static int stackLeft = MAX_STACK_DRAWN;
	private static int boltsLeft = Integer.MAX_VALUE; // until the first frame
	private static int emptyLeft = Integer.MAX_VALUE;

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
			Alert.PLAYERS.hit(Why.PLAYERS_DRAWN);
			return false;
		}
		if (!Config.entityGuard || isYours(entity)) return true;
		if (drawsNothing(entity)) return emptyLeft-- > 0; // nobody can tell, but looking at each still takes time
		if (DRAWN.draw(distanceSq, drawCost(entity))) return true;
		Alert.ENTITY_RENDER.hit(Why.ENTITIES_DRAWN);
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
		boolean yours = entity instanceof Player ? entity.getRootVehicle() == you.getRootVehicle()
			: entity.isVehicle() && entity.hasIndirectPassenger(you);
		if (yours) stackLeft--;
		return yours;
	}

	private static boolean drawsNothing(Entity entity) {
		EntityType<?> type = entity.getType();
		return (type == EntityTypes.INTERACTION || type == EntityTypes.MARKER) && !entity.hasCustomName() && !entity.isOnFire();
	}

	// An armor stand is cheap to keep around, but its model costs as much as a pig's. Worn and held items are models too.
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
}
