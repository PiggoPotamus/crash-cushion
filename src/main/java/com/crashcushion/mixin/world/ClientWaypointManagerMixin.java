package com.crashcushion.mixin.world;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.google.common.collect.Comparators;
import com.mojang.datafixers.util.Either;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.waypoints.ClientWaypointManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.waypoints.TrackedWaypoint;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

// The locator bar only gets the nearest waypoints.
@Mixin(ClientWaypointManager.class)
public abstract class ClientWaypointManagerMixin {
	@Unique
	private static final int MAX_WAYPOINTS = 256;

	@Shadow @Final private Map<Either<UUID, String>, TrackedWaypoint> waypoints;

	@WrapMethod(method = "forEachWaypoint")
	private void crashcushion$nearestOnly(Entity fromEntity, Consumer<TrackedWaypoint> consumer, Operation<Void> original) {
		if (this.waypoints.size() <= MAX_WAYPOINTS) {
			original.call(fromEntity, consumer);
			return;
		}
		Comparator<TrackedWaypoint> byDistance = Comparator.comparingDouble(waypoint -> waypoint.distanceSquared(fromEntity));
		List<TrackedWaypoint> nearest = this.waypoints.values().stream().collect(Comparators.least(MAX_WAYPOINTS, byDistance));
		nearest.reversed().forEach(consumer); // farthest first, like vanilla
	}
}
