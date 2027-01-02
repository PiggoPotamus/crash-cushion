package com.crashcushion.mixin.entity;

import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Every time a mob is on the ground, the game looks at all blocks below it for the closest one to its middle.
// That's a million blocks for the biggest slime at scale 16.
@Mixin(Entity.class)
public abstract class GroundSearchMixin {
	@WrapOperation(
		method = "checkSupportingBlock",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;findSupportingBlock(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/Optional;"
		)
	)
	private Optional<BlockPos> crashcushion$onlyTheMiddle(Level level, Entity entity, AABB area, Operation<Optional<BlockPos>> original) {
		double extra = (Math.max(area.getXsize(), area.getZsize()) - 64) / 2;
		if (extra > 0 && level.isClientSide() && Config.vanillaCrashFixes) {
			area = area.inflate(-Math.min(extra, area.getXsize() / 2), 0, -Math.min(extra, area.getZsize() / 2));
		}
		return original.call(level, entity, area);
	}
}
