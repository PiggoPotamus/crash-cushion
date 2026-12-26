package com.crashcushion.mixin;

import net.minecraft.client.resources.language.I18n;
import com.crashcushion.Config;
import com.crashcushion.guard.ConnectionGuard;
import com.crashcushion.guard.HoldToLeave;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public abstract class ScreenMixin {
	@Shadow public int width;
	@Shadow public int height;

	@Shadow protected abstract <T extends GuiEventListener & Renderable & NarratableEntry> T addRenderableWidget(T widget);

	@Inject(method = "init(II)V", at = @At("HEAD"))
	private void crashcushion$loading(int width, int height, CallbackInfo ci) {
		Screen screen = (Screen) (Object) this;
		if (screen instanceof LevelLoadingScreen || screen instanceof ProgressScreen) ConnectionGuard.onLoadingScreen();
	}

	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("TAIL"))
	private void crashcushion$holdToLeave(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		HoldToLeave.draw(graphics);
	}

	@Inject(method = "init(II)V", at = @At("TAIL"))
	private void crashcushion$addDisconnect(int width, int height, CallbackInfo ci) {
		Screen self = (Screen) (Object) this;
		// only while joining, after that Esc can be held
		if (!Config.loadingDisconnectButton || !(self instanceof LevelLoadingScreen) || !ConnectionGuard.joining()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.getConnection() == null || mc.isLocalServer()) return;

		Button button = Button.builder(Component.translatable("menu.disconnect"),
				b -> ConnectionGuard.disconnect(mc, I18n.get("crashcushion.loading")))
			.tooltip(Tooltip.create(Component.translatable("crashcushion.added")))
			.bounds(4, 4, 80, 20)
			.build();
		addRenderableWidget(button);
	}
}
