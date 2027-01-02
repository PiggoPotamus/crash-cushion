package com.crashcushion.mixin.world;

import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// A border with a negative size has its west side east of its east side. Building a box from that
// throws, either when something moves near it or when the border stops shrinking.
@Mixin(
	targets = {"net.minecraft.world.level.border.WorldBorder$MovingBorderExtent", "net.minecraft.world.level.border.WorldBorder$StaticBorderExtent"}
)
public abstract class WorldBorderMixin {
	@WrapOperation(
		method = {"getCollisionShape", "updateBox"},
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/phys/shapes/Shapes;box(DDDDDD)Lnet/minecraft/world/phys/shapes/VoxelShape;"
		)
	)
	private VoxelShape crashcushion$sortSides(double minX, double minY, double minZ, double maxX, double maxY,
			double maxZ, Operation<VoxelShape> original) {
		if (!Config.vanillaCrashFixes) return original.call(minX, minY, minZ, maxX, maxY, maxZ);
		return original.call(Math.min(minX, maxX), minY, Math.min(minZ, maxZ), Math.max(minX, maxX), maxY, Math.max(minZ, maxZ));
	}
}
