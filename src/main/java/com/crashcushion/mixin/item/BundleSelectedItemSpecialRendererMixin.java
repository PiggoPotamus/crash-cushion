package com.crashcushion.mixin.item;

import com.crashcushion.guard.item.BadBundles;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.item.BundleSelectedItemSpecialRenderer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BundleSelectedItemSpecialRenderer.class)
public abstract class BundleSelectedItemSpecialRendererMixin {
	// draw the selected invalid item on the bundle icon instead of nothing
	@WrapOperation(
		method = "update",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStackTemplate;create()Lnet/minecraft/world/item/ItemStack;")
	)
	private ItemStack crashcushion$showInvalid(ItemStackTemplate template, Operation<ItemStack> original) {
		return BadBundles.keep(template, original::call);
	}
}
