package com.crashcushion.mixin.network;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.block.BlockEntityGuard;
import com.crashcushion.guard.entity.EntityQueue;
import com.crashcushion.guard.entity.EntitySize;
import com.crashcushion.guard.entity.MoveGuard;
import com.crashcushion.guard.entity.OldPlayers;
import com.crashcushion.guard.entity.RotationGuard;
import com.crashcushion.guard.item.RecipeGuard;
import com.crashcushion.guard.item.WaitingMaps;
import com.crashcushion.guard.network.ConnectionGuard;
import com.crashcushion.guard.particle.ParticleGuard;
import com.crashcushion.guard.recover.FreezeGuard;
import com.crashcushion.guard.screen.AdvancementGuard;
import com.crashcushion.guard.screen.CachedList;
import com.crashcushion.guard.sound.SoundGuard;
import com.crashcushion.guard.text.ChatGuard;
import com.crashcushion.guard.world.ChunkGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.ClientRecipeBook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundMapItemDataPacket;
import net.minecraft.network.protocol.game.ClientboundMountScreenOpenPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundMoveMinecartPacket;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ClientboundProjectilePowerPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundRotateHeadPacket;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityLinkPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateAdvancementsPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
	@Shadow private ClientLevel level;
	@Unique private final AdvancementGuard crashcushion$advancements = new AdvancementGuard();

	@Shadow public abstract ClientAdvancements getAdvancements();

	@Unique
	private static final String ENSURE = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V";

	// checked on the network thread so dropped messages never get queued for the main thread.
	// signed player chat is left alone, skipping one would break the chat signature chain
	@Inject(method = {"handleSystemChat", "handleDisguisedChat"}, at = @At("HEAD"), cancellable = true)
	private void crashcushion$chat(CallbackInfo ci) {
		if (!Minecraft.getInstance().isSameThread() && ChatGuard.blockChat()) ci.cancel();
	}

	// Anything drawing the hunger bar can divide by a number made from this.
	@ModifyExpressionValue(
		method = "handleSetHealth",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundSetHealthPacket;getFood()I")
	)
	private int crashcushion$limitFood(int food) {
		return Config.vanillaCrashFixes ? Math.clamp(food, 0, 1000) : food;
	}

	// Any change to the player list makes the cached, sorted tab list stale (see CachedList). Teams are sorted by too.
	@Inject(
		method = {"handlePlayerInfoUpdate", "handlePlayerInfoRemove", "handleSetPlayerTeamPacket"},
		at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER)
	)
	private void crashcushion$playerListChanged(CallbackInfo ci) {
		CachedList.TAB_LIST.changed();
	}

	@Inject(method = "handleAddEntity", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$addEntity(ClientboundAddEntityPacket packet, CallbackInfo ci) {
		Vec3 position = new Vec3(packet.getX(), packet.getY(), packet.getZ());
		if (crashcushion$badTarget(position) || EntityQueue.holdSpawn(level, packet)) ci.cancel();
	}

	@WrapOperation(
		method = "handleAddEntity",
		at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")
	)
	private Object crashcushion$seen(Map<UUID, PlayerInfo> seen, Object id, Object player, Operation<Object> original) {
		if (Config.vanillaCrashFixes) {
			seen.remove(id); // it's the newest again
			OldPlayers.forget(seen, Map.Entry::getKey);
		}
		return original.call(seen, id, player);
	}

	@Inject(method = "handleSetEntityData", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$entityData(ClientboundSetEntityDataPacket packet, CallbackInfo ci) {
		if (EntityQueue.holdFollowup(packet.id(), packet)) ci.cancel();
	}

	@Inject(method = "handleSetEquipment", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$equipment(ClientboundSetEquipmentPacket packet, CallbackInfo ci) {
		if (EntityQueue.holdFollowup(packet.getEntity(), packet)) ci.cancel();
	}

	@Inject(method = "handleUpdateAttributes", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$attributes(ClientboundUpdateAttributesPacket packet, CallbackInfo ci) {
		if (EntityQueue.holdFollowup(packet.getEntityId(), packet)) ci.cancel();
	}

	@Inject(method = "handleTeleportEntity", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$teleport(ClientboundTeleportEntityPacket packet, CallbackInfo ci) {
		if (EntityQueue.holdFollowup(packet.id(), packet)) ci.cancel();
	}

	@Inject(method = "handleEntityPositionSync", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$positionSync(ClientboundEntityPositionSyncPacket sync, CallbackInfo ci) {
		// Later moves count from this position, so ignore it before vanilla remembers it.
		if (crashcushion$badTarget(sync.position().endPosition()) || EntityQueue.holdFollowup(sync.id(), sync)) ci.cancel();
	}

	// Vanilla copies this one straight into the old position too, which the camera reads.
	@Inject(method = "handleMoveVehicle", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$moveVehicle(ClientboundMoveVehiclePacket packet, CallbackInfo ci) {
		if (crashcushion$badTarget(packet.movingTo().position())) ci.cancel();
	}

	@Unique
	private static boolean crashcushion$badTarget(Vec3 position) {
		if (!Config.teleportGuard || !MoveGuard.badPosition(position)) return false;
		Alert.PACKET.hit(Why.TELEPORT);
		return true;
	}

	@Inject(method = "handleMoveEntity", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$moveEntity(ClientboundMoveEntityPacket packet, CallbackInfo ci) {
		if (packet instanceof MoveEntityPacketAccessor move && EntityQueue.holdFollowup(move.crashcushion$entityId(), packet)) ci.cancel();
	}

	@Inject(method = "handleRotateMob", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$rotateHead(ClientboundRotateHeadPacket packet, CallbackInfo ci) {
		if (packet instanceof RotateHeadPacketAccessor head && EntityQueue.holdFollowup(head.crashcushion$entityId(), packet)) ci.cancel();
	}

	@Inject(method = "handleMinecartAlongTrack", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$minecart(ClientboundMoveMinecartPacket packet, CallbackInfo ci) {
		if (EntityQueue.holdFollowup(packet.entityId(), packet)) ci.cancel();
	}

	@WrapOperation(
		method = "handleMinecartAlongTrack",
		at = @At(value = "INVOKE", target = "Ljava/util/List;addAll(Ljava/util/Collection;)Z")
	)
	private boolean crashcushion$limitSteps(List<Object> waiting, Collection<Object> steps, Operation<Boolean> original) {
		return !MoveGuard.tooManySteps(waiting.size(), steps.size()) && original.call(waiting, steps);
	}

	@WrapOperation(method = "readSectionList", at = @At(value = "INVOKE", target = "Ljava/util/Iterator;next()Ljava/lang/Object;"))
	private Object crashcushion$light(Iterator<byte[]> light, Operation<Object> original) {
		return Config.vanillaCrashFixes ? ChunkGuard.nextLight(light) : original.call(light);
	}

	@Inject(method = "handleUpdateMobEffect", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$addEffect(ClientboundUpdateMobEffectPacket packet, CallbackInfo ci) {
		if (EntityQueue.holdFollowup(packet.getEntityId(), packet)) ci.cancel();
	}

	@Inject(method = "handleRemoveMobEffect", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$removeEffect(ClientboundRemoveMobEffectPacket packet, CallbackInfo ci) {
		if (EntityQueue.holdFollowup(packet.entityId(), packet)) ci.cancel();
	}

	@Inject(method = "handleEntityLinkPacket", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$leash(ClientboundSetEntityLinkPacket packet, CallbackInfo ci) {
		if (EntityQueue.holdFollowup(packet.getSourceId(), packet)) ci.cancel();
	}

	@Inject(method = "handleProjectilePowerPacket", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$projectilePower(ClientboundProjectilePowerPacket packet, CallbackInfo ci) {
		if (EntityQueue.holdFollowup(packet.getId(), packet)) ci.cancel();
	}

	@Inject(method = "handleSetEntityMotion", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$motion(ClientboundSetEntityMotionPacket packet, CallbackInfo ci) {
		int motionId = packet.id();
		if (EntityQueue.holdFollowup(motionId, packet)) ci.cancel();
	}

	@Inject(
		method = "handleSetEntityPassengersPacket",
		at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER),
		cancellable = true
	)
	private void crashcushion$passengers(ClientboundSetPassengersPacket packet, CallbackInfo ci) {
		if (EntityQueue.holdPassengers(packet)) ci.cancel();
	}

	@WrapOperation(
		method = "handleSetEntityPassengersPacket",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z")
	)
	private boolean crashcushion$limitPile(Entity rider, Entity vehicle, boolean force, boolean events, Operation<Boolean> original) {
		return !MoveGuard.pileTooHigh(rider, vehicle) && original.call(rider, vehicle, force, events);
	}

	@Inject(method = "handleRemoveEntities", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER))
	private void crashcushion$remove(ClientboundRemoveEntitiesPacket packet, CallbackInfo ci) {
		packet.entityIds().forEach(EntityQueue::onRemove);
	}

	@WrapOperation(
		method = "handleBundlePacket",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/Packet;handle(Lnet/minecraft/network/PacketListener;)V")
	)
	private void crashcushion$onlyLoseOne(Packet<?> packet, PacketListener listener, Operation<Void> original) {
		FreezeGuard.packet(packet, () -> original.call(packet, listener));
	}

	@Inject(method = "handleRespawn", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER))
	private void crashcushion$respawn(ClientboundRespawnPacket packet, CallbackInfo ci) {
		EntityQueue.onRespawn();
	}

	@Inject(method = "handleLogin", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER))
	private void crashcushion$login(ClientboundLoginPacket packet, CallbackInfo ci) {
		WaitingMaps.clear();
		ConnectionGuard.onLogin(((ClientPacketListener) (Object) this).getConnection());
	}

	@Inject(method = "handleStopSoundEvent", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$stopSound(ClientboundStopSoundPacket packet, CallbackInfo ci) {
		if (SoundGuard.blockStop(packet.getName(), packet.getSource())) ci.cancel();
	}

	@Inject(method = "handleBlockEntityData", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$blockEntityData(ClientboundBlockEntityDataPacket packet, CallbackInfo ci) {
		if (BlockEntityGuard.holdUpdate(level, packet)) ci.cancel();
	}

	// Runs twice per packet: on the network thread, which only queues it, and then on the client thread.
	@WrapMethod(method = "handleParticleEvent")
	private void crashcushion$particlePacket(ClientboundLevelParticlesPacket packet, Operation<Void> original) {
		if (!Minecraft.getInstance().isSameThread()) {
			if (ParticleGuard.allowIncoming()) original.call(packet);
			return;
		}
		if (!ParticleGuard.beginPacket(packet.count())) return;
		try {
			if (!FreezeGuard.visual(() -> original.call(packet))) Minecraft.getInstance().particleEngine.clearParticles();
		} finally {
			ParticleGuard.endPacket();
		}
	}

	@ModifyExpressionValue(
		method = "handleParticleEvent",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundLevelParticlesPacket;count()I")
	)
	private int crashcushion$particleCount(int count) {
		FreezeGuard.check(); // asked for again before every particle
		return ParticleGuard.packetCount(count);
	}

	@Inject(method = "handleLevelEvent", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$levelEvent(ClientboundLevelEventPacket packet, CallbackInfo ci) {
		if (!packet.isGlobalEvent() && !ParticleGuard.allowLevelEvent(packet.getType())) ci.cancel();
	}

	@WrapOperation(
		method = "handleUpdateAdvancementsPacket",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/ClientAdvancements;update(Lnet/minecraft/network/protocol/game/ClientboundUpdateAdvancementsPacket;)V"
		)
	)
	private void crashcushion$batch(ClientAdvancements tree, ClientboundUpdateAdvancementsPacket update, Operation<Void> original) {
		crashcushion$advancements.accept(update, packet -> original.call(tree, packet));
	}

	@Inject(method = "handleSelectAdvancementsTab", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER))
	private void crashcushion$beforeTab(CallbackInfo ci) {
		crashcushion$advancements.flush(getAdvancements()::update);
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void crashcushion$flushProgress(CallbackInfo ci) {
		crashcushion$advancements.tick(update -> FreezeGuard.late((ClientPacketListener) (Object) this, update,
			() -> getAdvancements().update(update)));
	}

	@WrapMethod(method = "refreshRecipeBook")
	private void crashcushion$refreshLater(ClientRecipeBook recipeBook, Operation<Void> original) {
		if (!RecipeGuard.defer((ClientPacketListener) (Object) this, () -> original.call(recipeBook))) original.call(recipeBook);
	}

	@Inject(method = "handleExplosion", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$explosion(ClientboundExplodePacket packet, CallbackInfo ci) {
		if (!Config.explosionGuard) return;
		if (MoveGuard.badPosition(packet.center()) || !Float.isFinite(packet.radius()) || packet.radius() < 0
			|| packet.playerKnockback().map(MoveGuard::badMotion).orElse(false)) {
			Alert.PACKET.hit(Why.EXPLOSION);
			ci.cancel();
		}
	}

	@ModifyExpressionValue(
		method = "handleExplosion",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundExplodePacket;blockCount()I")
	)
	private int crashcushion$explosionBlocks(int original) {
		return Config.explosionGuard ? Math.clamp(original, 0, 2048) : original;
	}

	@ModifyExpressionValue(
		method = "handleExplosion",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundExplodePacket;radius()F")
	)
	private float crashcushion$explosionRadius(float original) {
		return Config.explosionGuard ? Math.min(original, 256.0F) : original;
	}

	// Every request loads the credits again, even while they are already playing.
	@Inject(method = "handleGameEvent", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$credits(ClientboundGameEventPacket packet, CallbackInfo ci) {
		if (!Config.vanillaCrashFixes || packet.getEvent() != ClientboundGameEventPacket.WIN_GAME) return;
		if (!(Minecraft.getInstance().gui.screen() instanceof WinScreen)) return;
		Alert.PACKET.hit(Why.CREDITS);
		ci.cancel();
	}

	// Every column is three slots. The widest vanilla mount has 5.
	@Inject(method = "handleMountScreenOpen", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$mountScreen(ClientboundMountScreenOpenPacket packet, CallbackInfo ci) {
		if (!EntitySize.badMountColumns(packet.getInventoryColumns())) return;
		Alert.PACKET.hit(Why.MOUNT);
		ci.cancel();
	}

	@Inject(method = "handleSoundEvent", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$sound(ClientboundSoundPacket packet, CallbackInfo ci) {
		if (SoundGuard.blockStart(packet.getSound(), packet.getSeed())) ci.cancel();
	}

	@Inject(method = "handleSoundEntityEvent", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$entitySound(ClientboundSoundEntityPacket packet, CallbackInfo ci) {
		if (SoundGuard.blockStart(packet.getSound(), packet.getSeed())) ci.cancel();
	}

	@Inject(method = "handleEntityEvent", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$totem(ClientboundEntityEventPacket packet, CallbackInfo ci) {
		if (packet.getEventId() == 35 && ParticleGuard.blockTotem()) ci.cancel();
	}

	@Inject(method = "handleMapItemData", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
	private void crashcushion$maps(ClientboundMapItemDataPacket packet, CallbackInfo ci) {
		if (level != null && WaitingMaps.hold(level, packet)) ci.cancel();
	}

	@Inject(method = "handleSetCamera", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER))
	private void crashcushion$spectate(ClientboundSetCameraPacket packet, CallbackInfo ci) {
		if (packet instanceof SetCameraPacketAccessor camera) EntityQueue.spectate(camera.crashcushion$cameraId());
	}

	// Runs for the new position, and again for the old one that frames are drawn from.
	@WrapOperation(
		method = "setValuesFromPositionPacket",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/entity/PositionMoveRotation;calculateAbsolute(Lnet/minecraft/world/entity/PositionMoveRotation;Lnet/minecraft/world/entity/PositionMoveRotation;Ljava/util/Set;)Lnet/minecraft/world/entity/PositionMoveRotation;"
		)
	)
	private static PositionMoveRotation crashcushion$move(PositionMoveRotation base, PositionMoveRotation change,
			Set<Relative> flags, Operation<PositionMoveRotation> original) {
		return MoveGuard.sanitize(base, original.call(base, RotationGuard.sanitize(base, change, flags), flags));
	}

	@WrapOperation(
		method = "handleRotatePlayer",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/entity/PositionMoveRotation;calculateAbsolute(Lnet/minecraft/world/entity/PositionMoveRotation;Lnet/minecraft/world/entity/PositionMoveRotation;Ljava/util/Set;)Lnet/minecraft/world/entity/PositionMoveRotation;"
		)
	)
	private PositionMoveRotation crashcushion$rotate(PositionMoveRotation base, PositionMoveRotation change,
			Set<Relative> flags, Operation<PositionMoveRotation> original) {
		return original.call(base, RotationGuard.sanitize(base, change, flags), flags);
	}

	@ModifyExpressionValue(
		method = "handleEntityPositionSync",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundEntityPositionSyncPacket;yRot()F")
	)
	private float crashcushion$syncYRot(float rot, @Local Entity entity, @Local(argsOnly = true) ClientboundEntityPositionSyncPacket sync) {
		return RotationGuard.reject(sync.yRot(), sync.xRot()) ? entity.getYRot() : rot;
	}

	@ModifyExpressionValue(
		method = "handleEntityPositionSync",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ClientboundEntityPositionSyncPacket;xRot()F")
	)
	private float crashcushion$syncXRot(float rot, @Local Entity entity, @Local(argsOnly = true) ClientboundEntityPositionSyncPacket sync) {
		return RotationGuard.reject(sync.yRot(), sync.xRot()) ? entity.getXRot() : rot;
	}
}
