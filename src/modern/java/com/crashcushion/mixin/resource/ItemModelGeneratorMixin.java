package com.crashcushion.mixin.resource;

import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Collection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Every edge in the picture of an item gets a side. A big one with only dots has millions.
@Mixin(targets = "net.minecraft.client.resources.model.cuboid.ItemModelGenerator$FaceBuilder")
public abstract class ItemModelGeneratorMixin {
	@WrapOperation(method = "flush", at = @At(value = "INVOKE", target = "Ljava/util/Collection;add(Ljava/lang/Object;)Z"))
	private boolean crashcushion$limit(Collection<Object> sides, Object side, Operation<Boolean> original) {
		return (sides.size() < 250_000 || !Config.packFixes) && original.call(sides, side);
	}
}
