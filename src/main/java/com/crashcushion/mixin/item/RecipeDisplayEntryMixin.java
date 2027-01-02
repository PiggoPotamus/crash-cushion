package com.crashcushion.mixin.item;

import com.crashcushion.guard.item.RecipeSize;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.RecipeDisplayEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RecipeDisplayEntry.class)
public abstract class RecipeDisplayEntryMixin {
	@ModifyReturnValue(method = "resultItems", at = @At("RETURN"))
	private List<ItemStack> crashcushion$limitResults(List<ItemStack> results) {
		return RecipeSize.limitResults(results);
	}
}
