package com.crashcushion.mixin.item;

import com.crashcushion.config.Config;
import com.crashcushion.guard.item.RecipeSize;
import java.util.Map;
import net.minecraft.client.ClientRecipeBook;
import net.minecraft.world.item.crafting.display.RecipeDisplayEntry;
import net.minecraft.world.item.crafting.display.RecipeDisplayId;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientRecipeBook.class)
public abstract class ClientRecipeBookMixin {
	@Shadow @Final private Map<RecipeDisplayId, RecipeDisplayEntry> known;

	@Inject(method = "add", at = @At("HEAD"), cancellable = true)
	private void crashcushion$limitRecipes(RecipeDisplayEntry entry, CallbackInfo ci) {
		if (!known.containsKey(entry.id()) && RecipeSize.tooManyRecipes(known.size())) ci.cancel();
	}

	@Inject(method = "addHighlight", at = @At("HEAD"), cancellable = true)
	private void crashcushion$onlyKnown(RecipeDisplayId id, CallbackInfo ci) {
		if (Config.recipeFixes && !known.containsKey(id)) ci.cancel();
	}
}
