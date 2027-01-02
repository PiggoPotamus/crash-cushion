package com.crashcushion.mixin.item;

import com.crashcushion.guard.item.ItemGuard;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.item.component.AttackRange;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// The game looks this far ahead of you every frame while you hold the item. Commands are limited to
// 64 blocks, but the server can send any number.
@Mixin(AttackRange.class)
public abstract class AttackRangeMixin {
	@ModifyReturnValue(method = {"effectiveMinRange", "effectiveMaxRange", "hitboxMargin"}, at = @At("RETURN"))
	private float crashcushion$limitReach(float blocks) {
		return ItemGuard.limitReach(blocks);
	}
}
