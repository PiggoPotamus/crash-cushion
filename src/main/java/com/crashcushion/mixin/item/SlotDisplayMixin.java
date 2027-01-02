package com.crashcushion.mixin.item;

import com.crashcushion.guard.item.RecipeSize;
import java.util.List;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Shows nothing instead of millions of items.
@Mixin(SlotDisplay.class)
public interface SlotDisplayMixin {
	@Inject(method = "resolveForStacks", at = @At("HEAD"), cancellable = true)
	private void crashcushion$limitItems(ContextMap context, CallbackInfoReturnable<List<ItemStack>> cir) {
		if (RecipeSize.tooLarge((SlotDisplay) this)) cir.setReturnValue(List.of());
	}

	@Inject(method = "resolveForFirstStack", at = @At("HEAD"), cancellable = true)
	private void crashcushion$limitItemsBeforeFirst(ContextMap context, CallbackInfoReturnable<ItemStack> cir) {
		if (RecipeSize.tooLarge((SlotDisplay) this)) cir.setReturnValue(ItemStack.EMPTY);
	}
}
