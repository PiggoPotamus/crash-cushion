package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.Broken;
import com.crashcushion.guard.recover.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;

// The frame is lost and RenderReset closes the screen, so it doesn't count as crashing on something unknown.
@Mixin(Screen.class)
public abstract class RecoverScreenMixin {
	@WrapMethod(method = "extractRenderStateWithTooltipAndSubtitles")
	private void crashcushion$extract(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, Operation<Void> original) {
		try {
			original.call(graphics, mouseX, mouseY, a);
		} catch (Throwable e) {
			FreezeGuard.blame(() -> Broken.drawnScreen((Screen) (Object) this));
			throw e;
		}
	}
}
