package com.crashcushion.mixin.entity;

import com.crashcushion.guard.entity.EntitySize;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.decoration.painting.PaintingVariant;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// The server can make up a painting of any size, and drawing looks up the light for every block of it.
@Mixin(PaintingVariant.class)
public abstract class PaintingVariantMixin {
	@ModifyReturnValue(method = {"width", "height"}, at = @At("RETURN"))
	private int crashcushion$limitSize(int blocks) {
		return EntitySize.limitPainting(blocks);
	}
}
