package com.crashcushion.mixin;

import com.crashcushion.Config;
import com.crashcushion.CrashCushion;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.serialization.DataResult;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.component.BundleContents;
import org.apache.commons.lang3.math.Fraction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// See BundleContentsMutableMixin. A bundle weighs 1/16 more than what's in it, and adding that can overflow too.
@Mixin(BundleContents.Mutable.class)
public abstract class BundleInBundleMixin {
	@WrapOperation(method = {"tryInsert", "tryTransfer"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/component/BundleContents;getWeight(Lnet/minecraft/world/item/ItemInstance;)Lcom/mojang/serialization/DataResult;"))
	private DataResult<Fraction> crashcushion$safeWeight(ItemInstance item, Operation<DataResult<Fraction>> original) {
		if (!Config.bundleFix || !CrashCushion.onClientThread()) return original.call(item);
		try {
			return original.call(item);
		} catch (ArithmeticException e) {
			CrashCushion.bundleClickRejected = true;
			return DataResult.error(() -> "Excessive total bundle weight"); // doesn't fit
		}
	}
}
