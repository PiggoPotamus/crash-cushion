package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.Broken;
import com.crashcushion.guard.recover.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;

// see RecoverKeyMixin
@Mixin(MouseHandler.class)
public abstract class RecoverMouseMixin {
	@WrapMethod(method = "onButton")
	private void crashcushion$button(long window, MouseButtonInfo button, int action, Operation<Void> original) {
		FreezeGuard.input(() -> original.call(window, button, action));
	}

	@WrapMethod(method = "onScroll")
	private void crashcushion$scroll(long window, double x, double y, Operation<Void> original) {
		FreezeGuard.input(() -> original.call(window, x, y));
	}

	// moving and dragging. Nothing around this ignores errors
	@WrapMethod(method = "handleAccumulatedMovement")
	private void crashcushion$move(Operation<Void> original) {
		FreezeGuard.game(Broken::screen, () -> original.call());
	}
}
