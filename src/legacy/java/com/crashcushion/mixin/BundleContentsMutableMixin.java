package com.crashcushion.mixin;

import com.crashcushion.Config;
import com.crashcushion.CrashCushion;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import org.apache.commons.lang3.math.Fraction;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// MC-313737, MC-313744: a bundle's weight is a fraction with int parts. Items with unusual max stack
// sizes overflow it, and putting one in, taking one out or just hovering the bundle crashes.
@Mixin(BundleContents.Mutable.class)
public abstract class BundleContentsMutableMixin {
	@Shadow private Fraction weight;
	@Unique private Runnable crashcushion$putBack = () -> {};

	// an item that can't be added up doesn't fit
	@WrapMethod(method = "getMaxAmountToAdd")
	private int crashcushion$safeAmount(ItemStack item, Operation<Integer> original) {
		if (!Config.bundleFix || !CrashCushion.onClientThread()) return original.call(item);
		try {
			return original.call(item);
		} catch (ArithmeticException e) {
			CrashCushion.bundleClickRejected = true;
			return 0;
		}
	}

	// dividing can work while adding it up doesn't
	@WrapOperation(method = "getMaxAmountToAdd", at = @At(value = "INVOKE", target = "Lorg/apache/commons/lang3/math/Fraction;divideBy(Lorg/apache/commons/lang3/math/Fraction;)Lorg/apache/commons/lang3/math/Fraction;", remap = false))
	private Fraction crashcushion$tryAdding(Fraction left, Fraction itemWeight, Operation<Fraction> original) {
		if (Config.bundleFix && CrashCushion.onClientThread()) this.weight.add(itemWeight);
		return original.call(left, itemWeight);
	}

	// The game takes the item out before it finds out that it can't.
	@WrapMethod(method = "removeOne")
	private @Nullable ItemStack crashcushion$safeRemove(Operation<ItemStack> original) {
		if (!Config.bundleFix || !CrashCushion.onClientThread()) return original.call();
		try {
			return original.call();
		} catch (ArithmeticException e) {
			crashcushion$putBack.run();
			CrashCushion.bundleClickRejected = true;
			return null;
		} finally {
			crashcushion$putBack = () -> {};
		}
	}

	@WrapOperation(method = "removeOne", at = @At(value = "INVOKE", target = "Ljava/util/List;remove(I)Ljava/lang/Object;"))
	private Object crashcushion$rememberItem(List<Object> items, int slot, Operation<Object> original) {
		Object item = original.call(items, slot);
		crashcushion$putBack = () -> items.add(slot, item);
		return item;
	}
}
