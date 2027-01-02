package com.crashcushion.mixin.screen;

import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.state.WindowRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// MC-310211: GUI elements in a clipped area that's off screen (a scrolling button label past the edge
// of a small window) crash the game: "Scissor size must be >0". They can't be seen, so skip them.
@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
	@Inject(method = "addElementToMesh", at = @At("HEAD"), cancellable = true)
	private void crashcushion$skipOffScreen(GuiElementRenderState element, CallbackInfo ci) {
		ScreenRectangle area = element.scissorArea();
		if (area == null || !Config.vanillaCrashFixes) return;
		WindowRenderState window = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState;
		int scale = window.guiScale;
		boolean visible = area.width() > 0 && area.height() > 0 && area.right() > 0 && area.bottom() > 0
			&& area.left() * scale < window.width && area.top() * scale < window.height;
		if (!visible) ci.cancel();
	}

	// partly off screen: keep the part that's on it
	@WrapOperation(
		method = "enableScissor",
		at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/RenderPass;enableScissor(IIII)V")
	)
	private void crashcushion$clampScissor(RenderPass pass, int x, int y, int width, int height, Operation<Void> original) {
		if (!Config.vanillaCrashFixes) {
			original.call(pass, x, y, width, height);
			return;
		}
		WindowRenderState window = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState;
		int left = Math.max(x, 0);
		int bottom = Math.max(y, 0);
		original.call(pass, left, bottom, Math.min(x + width, window.width) - left, Math.min(y + height, window.height) - bottom);
	}
}
