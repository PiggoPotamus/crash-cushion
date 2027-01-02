package com.crashcushion.mixin.screen;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import java.util.Deque;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Toasts wait in a queue with no limit, 5 on screen at a time for 5 seconds each, so advancement
// spam leaves you with toasts for an hour. Only the ones servers can spam are capped.
@Mixin(ToastManager.class)
public abstract class ToastManagerMixin {
	@Shadow @Final private Deque<Toast> queued;

	@Unique
	private static boolean crashcushion$isLimited(Toast toast) {
		return toast instanceof AdvancementToast || toast instanceof RecipeToast;
	}

	@Inject(method = "addToast", at = @At("HEAD"), cancellable = true)
	private void crashcushion$toastLimit(Toast toast, CallbackInfo ci) {
		if (!Config.toastGuard || !crashcushion$isLimited(toast)) return;
		int max = Config.maxQueuedToasts;
		if (this.queued.size() >= max && this.queued.stream().filter(ToastManagerMixin::crashcushion$isLimited).count() >= max) {
			Alert.TOAST.hit(Why.POPUPS);
			ci.cancel();
		}
	}
}
