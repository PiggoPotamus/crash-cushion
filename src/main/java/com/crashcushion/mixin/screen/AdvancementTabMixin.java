package com.crashcushion.mixin.screen;

import com.crashcushion.guard.screen.AdvancementOrder;
import java.util.Map;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Every advancement in a tab is compared with all others in it, both when it's added and when it's drawn.
@Mixin(AdvancementTab.class)
public abstract class AdvancementTabMixin {
	@Shadow @Final private Map<?, ?> widgets;

	@Inject(method = "addAdvancement", at = @At("HEAD"), cancellable = true)
	private void crashcushion$limitTab(CallbackInfo ci) {
		if (AdvancementOrder.tabFull(widgets.size())) ci.cancel();
	}
}
