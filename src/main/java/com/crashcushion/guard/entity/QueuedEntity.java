package com.crashcushion.guard.entity;

import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundMoveMinecartPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket;
import net.minecraft.network.protocol.game.ClientboundRotateHeadPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.network.protocol.game.VecDeltaCodec;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

// An entity waiting to spawn. Updates change what it will look like instead of piling up, so it
// arrives where the server has it now, however long it waited.
public final class QueuedEntity {
	private static final int MAX_ATTRIBUTE_PACKETS = 64;

	final ClientboundAddEntityPacket spawn;
	final long since;
	final @Nullable PlayerInfo info; // only for players
	BlockPos box; // where its highlight box is

	// Relative moves count from the last position the server sent. A teleport packet moves the
	// entity without changing that, so the two are kept apart.
	private final VecDeltaCodec codec = new VecDeltaCodec();
	private Vec3 base;
	private @Nullable Vec3 teleported;
	private Vec3 motion;
	private float yaw;
	private float pitch;
	private double headYaw;
	private boolean changed;

	private @Nullable Map<Integer, SynchedEntityData.DataValue<?>> data;
	private @Nullable Map<EquipmentSlot, ItemStack> gear;
	private @Nullable Map<Set<Object>, ClientboundUpdateAttributesPacket> attributes;
	private @Nullable Map<Holder<MobEffect>, ClientboundUpdateMobEffectPacket> effects;
	private @Nullable Map<Class<?>, Packet<? super ClientGamePacketListener>> others;

	public QueuedEntity(ClientboundAddEntityPacket spawn, long since) {
		this(spawn, since, null);
	}

	QueuedEntity(ClientboundAddEntityPacket spawn, long since, @Nullable PlayerInfo info) {
		this.info = info;
		this.spawn = spawn;
		this.since = since;
		base = new Vec3(spawn.getX(), spawn.getY(), spawn.getZ());
		box = BlockPos.containing(base);
		codec.setBase(base);
		motion = spawn.getMovement();
		yaw = spawn.getYRot();
		pitch = spawn.getXRot();
		headYaw = spawn.getYHeadRot();
	}

	// not kept, the settings can change while it waits
	double cost() {
		return EntityGuard.cost(spawn.getType());
	}

	Vec3 position() {
		return teleported == null ? base : teleported;
	}

	public void update(Packet<? super ClientGamePacketListener> packet) {
		switch (packet) {
			case ClientboundMoveEntityPacket move -> {
				if (move.hasPosition()) moveTo(move.getPositionDelta().decode(codec).endPosition());
				if (move.hasRotation()) turn(move.getYRot(), move.getXRot());
			}
			case ClientboundEntityPositionSyncPacket sync -> {
				moveTo(sync.position().endPosition());
				turn(sync.yRot(), sync.xRot());
			}
			case ClientboundTeleportEntityPacket teleport -> teleport(teleport);
			case ClientboundMoveMinecartPacket cart -> {
				if (cart.lerpSteps().isEmpty()) return;
				var last = cart.lerpSteps().getLast();
				moveTo(last.position());
				turn(last.yRot(), last.xRot());
				motion = last.movement();
			}
			case ClientboundRotateHeadPacket head -> {
				headYaw = head.getYHeadRot();
				changed = true;
			}
			case ClientboundSetEntityMotionPacket motionPacket -> {
				motion = motionPacket.movement();
				changed = true;
			}
			case ClientboundSetEntityDataPacket values -> {
				if (data == null) data = new LinkedHashMap<>();
				for (var value : values.packedItems()) data.put(value.id(), value);
			}
			case ClientboundSetEquipmentPacket worn -> {
				if (gear == null) gear = new EnumMap<>(EquipmentSlot.class);
				for (var slot : worn.getSlots()) gear.put(slot.getFirst(), slot.getSecond());
			}
			case ClientboundUpdateAttributesPacket update -> attributes(update);
			case ClientboundUpdateMobEffectPacket effect -> {
				if (effects == null) effects = new LinkedHashMap<>();
				effects.put(effect.getEffect(), effect);
			}
			case ClientboundRemoveMobEffectPacket effect -> {
				if (effects != null) effects.remove(effect.effect());
			}
			// leashes and projectile power: only the last one matters
			default -> {
				if (others == null) others = new LinkedHashMap<>();
				others.put(packet.getClass(), packet);
			}
		}
	}

	private void moveTo(Vec3 position) {
		if (MoveGuard.badPosition(position)) return;
		base = position;
		codec.setBase(position);
		teleported = null;
		changed = true;
	}

	private void turn(float newYaw, float newPitch) {
		if (RotationGuard.reject(newYaw, newPitch)) return;
		yaw = newYaw;
		pitch = newPitch;
		changed = true;
	}

	private void teleport(ClientboundTeleportEntityPacket packet) {
		var now = new PositionMoveRotation(position(), motion, yaw, pitch);
		var target = MoveGuard.sanitize(now, PositionMoveRotation.calculateAbsolute(now,
			RotationGuard.sanitize(now, packet.change(), packet.relatives()), packet.relatives()));
		teleported = target.position();
		motion = target.deltaMovement();
		yaw = target.yRot();
		pitch = target.xRot();
		changed = true;
	}

	// Each packet has the current values of a few attributes, so it replaces older ones that
	// have nothing else in them.
	private void attributes(ClientboundUpdateAttributesPacket packet) {
		if (attributes == null) attributes = new LinkedHashMap<>();
		Set<Object> names = new HashSet<>();
		for (var value : packet.getValues()) names.add(value.attribute());
		attributes.keySet().removeIf(names::containsAll);
		if (attributes.size() >= MAX_ATTRIBUTE_PACKETS) attributes.remove(attributes.keySet().iterator().next());
		attributes.put(names, packet);
	}

	// what vanilla should handle now, in this order
	public List<Packet<? super ClientGamePacketListener>> packets() {
		List<Packet<? super ClientGamePacketListener>> packets = new ArrayList<>();
		int id = spawn.getId();
		packets.add(!changed ? spawn : new ClientboundAddEntityPacket(id, spawn.getUUID(), base.x, base.y, base.z, pitch, yaw,
			spawn.getType(), spawn.getData(), motion, headYaw));
		if (teleported != null) {
			packets.add(new ClientboundTeleportEntityPacket(id, new PositionMoveRotation(teleported, motion, yaw, pitch), Set.of(), false));
		}
		if (data != null) packets.add(new ClientboundSetEntityDataPacket(id, List.copyOf(data.values())));
		if (attributes != null) packets.addAll(attributes.values());
		if (effects != null) packets.addAll(effects.values());
		if (gear != null) {
			List<Pair<EquipmentSlot, ItemStack>> slots = new ArrayList<>();
			gear.forEach((slot, item) -> slots.add(Pair.of(slot, item)));
			packets.add(new ClientboundSetEquipmentPacket(id, slots));
		}
		if (others != null) packets.addAll(others.values());
		return packets;
	}
}
