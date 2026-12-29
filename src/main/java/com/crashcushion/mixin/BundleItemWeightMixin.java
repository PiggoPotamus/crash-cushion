package com.crashcushion.mixin;

import com.crashcushion.Config;
import com.crashcushion.CrashCushion;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import org.apache.commons.lang3.math.Fraction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// See BundleContentsMutableMixin. Taking one out only works out its weight again since 26.3.
@Mixin(BundleContents.Mutable.class)
public abstract class BundleItemWeightMixin {
	@WrapOperation(method = "removeOne", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/component/BundleContents$Mutable;getStackedWeight(Lnet/minecraft/world/item/ItemStack;)Lorg/apache/commons/lang3/math/Fraction;"))
	private Fraction crashcushion$safeWeight(ItemStack stack, Operation<Fraction> original) {
		if (!Config.bundleFix || !CrashCushion.onClientThread()) return original.call(stack);
		try {
			return original.call(stack);
		} catch (ArithmeticException | IllegalStateException e) {
			return Fraction.ZERO;
		}
	}
}
