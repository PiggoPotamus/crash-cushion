package com.crashcushion.mixin.screen;

import com.crashcushion.config.Config;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The server can replace the trades with a shorter list while a later one is selected, and vanilla
// still draws the one that was selected. Fixed in 26.4.
@Mixin(MerchantScreen.class)
public abstract class MerchantScreenMixin {
	@Shadow private int shopItem;
	@Shadow int scrollOff;

	@Inject(method = "extractContents", at = @At("HEAD"))
	private void crashcushion$stayInList(CallbackInfo ci) {
		if (!Config.vanillaCrashFixes) return;
		int trades = ((MerchantScreen) (Object) this).getMenu().getOffers().size();
		shopItem = Math.clamp(shopItem, 0, Math.max(0, trades - 1));
		scrollOff = Math.clamp(scrollOff, 0, Math.max(0, trades - 7)); // 7 are shown at once
	}
}
