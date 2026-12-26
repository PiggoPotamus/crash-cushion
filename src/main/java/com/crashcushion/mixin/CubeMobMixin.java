package com.crashcushion.mixin;

import com.crashcushion.guard.PacketGuard;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// A landing slime makes 16 particles for each block of its width, so a huge one never stops.
@Mixin(AbstractCubeMob.class)
public abstract class CubeMobMixin {
	@ModifyReturnValue(method = "getSize", at = @At("RETURN"))
	private int crashcushion$limitSize(int size) {
		return ((AbstractCubeMob) (Object) this).level().isClientSide() ? PacketGuard.limitSlime(size) : size;
	}
}
