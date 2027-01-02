package com.crashcushion.mixin.screen;

import com.crashcushion.guard.item.ItemGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.screens.inventory.LoomScreen;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// The server decides what's in the result slot, and the preview crashes if it isn't a banner.
@Mixin(LoomScreen.class)
public abstract class LoomScreenMixin {
	@ModifyExpressionValue(method = "extractBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getItem()Lnet/minecraft/world/item/Item;"))
	private Item crashcushion$onlyBanners(Item item) {
		return ItemGuard.bannerFor(item);
	}
}
