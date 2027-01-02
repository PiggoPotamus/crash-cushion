package com.crashcushion.mixin.item;

import com.crashcushion.CrashCushion;
import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

// MC-313737, MC-313744: a bundle's weight is a fraction with int parts, and items with unusual max stack sizes
// overflow it. Emptying a bundle like that by using it crashes, also when another player does it.
@Mixin(BundleItem.class)
public abstract class BundleItemMixin {
	@WrapMethod(method = "dropContent(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;)Z")
	private boolean crashcushion$drop(ItemStack bundle, Player player, Operation<Boolean> original) {
		try {
			return original.call(bundle, player);
		} catch (ArithmeticException e) {
			if (!Config.itemFixes || !CrashCushion.onClientThread()) throw e;
			return false;
		}
	}
}
