package com.crashcushion.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.datafixers.util.Either;
import com.crashcushion.Config;
import java.util.Comparator;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.waypoints.ClientWaypointManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.waypoints.TrackedWaypoint;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

// Limit the locator bar to nearby waypoints before drawing icons.
@Mixin(ClientWaypointManager.class)
public abstract class ClientWaypointManagerMixin {
	@Shadow @Final private Map<Either<UUID, String>, TrackedWaypoint> waypoints;

	@WrapMethod(method = "forEachWaypoint")
	private void crashcushion$nearestOnly(Entity fromEntity, Consumer<TrackedWaypoint> consumer, Operation<Void> original) {
		int limit = Config.maxWaypointsDrawn;
		if (this.waypoints.size() <= limit) {
			original.call(fromEntity, consumer);
			return;
		}
		// one pass that drops the farthest whenever there's one too many, instead of sorting them all
		PriorityQueue<Map.Entry<Double, TrackedWaypoint>> nearest = new PriorityQueue<>(Map.Entry.comparingByKey(Comparator.reverseOrder()));
		for (TrackedWaypoint waypoint : this.waypoints.values()) {
			nearest.add(Map.entry(waypoint.distanceSquared(fromEntity), waypoint));
			if (nearest.size() > limit) nearest.poll();
		}
		while (!nearest.isEmpty()) consumer.accept(nearest.poll().getValue()); // farthest first, like vanilla
	}
}
