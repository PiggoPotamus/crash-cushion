package com.crashcushion.mixin.item;

import com.crashcushion.guard.item.BadBundles;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientBundleTooltip;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientBundleTooltip.class)
public abstract class ClientBundleTooltipMixin {
	// show invalid bundle items in the preview instead of an empty slot
	@WrapOperation(
		method = {"extractSlot", "extractSelectedItemTooltip"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStackTemplate;create()Lnet/minecraft/world/item/ItemStack;")
	)
	private ItemStack crashcushion$showInvalid(ItemStackTemplate template, Operation<ItemStack> original) {
		return BadBundles.keep(template, original::call);
	}
}
