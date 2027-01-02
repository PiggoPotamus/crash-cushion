package com.crashcushion.mixin.resource;

import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Set;
import net.minecraft.client.resources.model.cuboid.ItemModelGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Every edge in the picture of an item gets a side. A big one with only dots has millions.
@Mixin(ItemModelGenerator.class)
public abstract class ItemModelGeneratorMixin {
	@WrapOperation(method = "checkTransition", at = @At(value = "INVOKE", target = "Ljava/util/Set;add(Ljava/lang/Object;)Z"))
	private static boolean crashcushion$limit(Set<Object> sides, Object side, Operation<Boolean> original) {
		return (sides.size() < 250_000 || !Config.packFixes) && original.call(sides, side);
	}
}
