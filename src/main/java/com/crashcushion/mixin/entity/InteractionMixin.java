package com.crashcushion.mixin.entity;

import com.crashcushion.guard.entity.EntitySize;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Interaction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// The server can look through an entity whose height is NaN. That puts your eyes at NaN, where the
// search for the block you are looking at never ends. Interactions are the only entities with any size.
@Mixin(Interaction.class)
public abstract class InteractionMixin {
	@ModifyReturnValue(method = {"getWidth", "getHeight"}, at = @At("RETURN"))
	private float crashcushion$limitSize(float size) {
		return ((Interaction) (Object) this).level().isClientSide() ? EntitySize.limitSize(size) : size;
	}
}
