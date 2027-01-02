package com.crashcushion.mixin.screen;

import com.crashcushion.config.Config;
import java.util.List;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// one recipe toast collects every recipe unlocked while it's up, and each one restarts its timer,
// so recipe spam grows it forever
@Mixin(RecipeToast.class)
public abstract class RecipeToastMixin {
	@Shadow @Final private List<?> recipeItems;

	@Inject(method = "addItem", at = @At("HEAD"), cancellable = true)
	private void crashcushion$recipeLimit(ItemStack station, ItemStack unlocked, CallbackInfo ci) {
		if (Config.toastGuard && this.recipeItems.size() >= 2048) ci.cancel();
	}
}
