package com.crashcushion.mixin;

import com.crashcushion.CrashCushion;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.crashcushion.Config;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import org.apache.commons.lang3.math.Fraction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// MC-313737, MC-313744: a bundle's weight is a fraction with int parts. Items with unusual max stack
// sizes overflow it, and putting one in, taking one out or just hovering the bundle crashes.
@Mixin(BundleContents.Mutable.class)
public abstract class BundleContentsMutableMixin {
	@Shadow private Fraction weight;

	// an item that can't be added up doesn't fit
	@WrapMethod(method = "getMaxAmountToAdd")
	private int crashcushion$safeAmount(Fraction itemWeight, Operation<Integer> original) {
		if (!Config.bundleFix || !CrashCushion.onClientThread()) return original.call(itemWeight);
		try {
			this.weight.add(itemWeight);
			return original.call(itemWeight);
		} catch (ArithmeticException e) {
			return 0;
		}
	}

	// taking an item out always works, the weight just stays as it was if it can't be worked out
	@WrapOperation(method = "removeOne", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/component/BundleContents$Mutable;getStackedWeight(Lnet/minecraft/world/item/ItemStack;)Lorg/apache/commons/lang3/math/Fraction;"))
	private Fraction crashcushion$safeWeight(ItemStack stack, Operation<Fraction> original) {
		if (!Config.bundleFix || !CrashCushion.onClientThread()) return original.call(stack);
		try {
			return original.call(stack);
		} catch (ArithmeticException | IllegalStateException e) {
			return Fraction.ZERO;
		}
	}

	@WrapOperation(method = "removeOne", at = @At(value = "INVOKE", target = "Lorg/apache/commons/lang3/math/Fraction;subtract(Lorg/apache/commons/lang3/math/Fraction;)Lorg/apache/commons/lang3/math/Fraction;", remap = false))
	private Fraction crashcushion$safeSubtract(Fraction total, Fraction removed, Operation<Fraction> original) {
		if (!Config.bundleFix || !CrashCushion.onClientThread()) return original.call(total, removed);
		try {
			return original.call(total, removed);
		} catch (ArithmeticException e) {
			return total;
		}
	}
}
