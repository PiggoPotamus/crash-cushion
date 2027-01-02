package com.crashcushion.mixin.item;

import com.crashcushion.guard.item.BadBundles;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.BundleContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BundleContents.class)
public abstract class BundleContentsMixin {
	// create() turns invalid items into empty stacks, and toImmutable() then crashes on the empty
	// stack the next time the bundle changes (hovering it selects/unselects an item).
	// Keeping the item as-is means the bundle round-trips without losing or reordering anything.
	@WrapOperation(
		method = "asMutable",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStackTemplate;create()Lnet/minecraft/world/item/ItemStack;")
	)
	private ItemStack crashcushion$keepInvalid(ItemStackTemplate template, Operation<ItemStack> original) {
		return BadBundles.keep(template, original::call);
	}
}
