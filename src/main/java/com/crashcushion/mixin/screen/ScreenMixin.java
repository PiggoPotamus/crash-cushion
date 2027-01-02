package com.crashcushion.mixin.screen;

import com.crashcushion.config.ConfigScreen;
import com.crashcushion.guard.network.ConnectionGuard;
import com.crashcushion.guard.network.HoldToLeave;
import com.crashcushion.guard.text.TextGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public abstract class ScreenMixin {
	@Shadow protected abstract <T extends GuiEventListener & Renderable & NarratableEntry> T addRenderableWidget(T widget);

	@WrapMethod(method = "getTooltipFromItem")
	private static List<Component> crashcushion$hover(Minecraft mc, ItemStack item, Operation<List<Component>> original) {
		return TextGuard.reading(TextGuard.Source.TOOLTIP, () -> original.call(mc, item));
	}

	@Inject(method = "init(II)V", at = @At("HEAD"))
	private void crashcushion$loading(int width, int height, CallbackInfo ci) {
		Screen screen = (Screen) (Object) this;
		if (screen instanceof LevelLoadingScreen || screen instanceof ProgressScreen) ConnectionGuard.onLoadingScreen();
	}

	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("TAIL"))
	private void crashcushion$holdToLeave(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		HoldToLeave.draw(graphics);
	}

	@Unique
	private boolean crashcushion$hasButton(Component label) {
		return ((Screen) (Object) this).children().stream()
			.anyMatch(child -> child instanceof Button button && button.getMessage().equals(label));
	}

	// only if it was us
	@Inject(method = "init(II)V", at = @At("TAIL"))
	private void crashcushion$afterKick(int width, int height, CallbackInfo ci) {
		Screen self = (Screen) (Object) this;
		if (!(self instanceof DisconnectedScreen) || !self.getTitle().equals(Component.translatable("crashcushion.kicked"))) return;
		Component log = Component.translatable("crashcushion.log");
		// coming back from the settings, the buttons are still there
		if (crashcushion$hasButton(log)) return;
		Minecraft mc = Minecraft.getInstance();
		int logWidth = mc.font.width(log) + 12;
		addRenderableWidget(Button.builder(log,
				b -> com.mojang.blaze3d.Blaze3D.openPath(FabricLoader.getInstance().getGameDir().resolve("logs")))
			.tooltip(Tooltip.create(Component.translatable("crashcushion.log.help")))
			.bounds(4, 4, logWidth, 20)
			.build());
		Component settings = Component.translatable("crashcushion.settings");
		addRenderableWidget(Button.builder(settings, b -> mc.gui.setScreen(new ConfigScreen(self, "Connection")))
			.tooltip(Tooltip.create(Component.translatable("crashcushion.settings.help")))
			.bounds(8 + logWidth, 4, mc.font.width(settings) + 12, 20)
			.build());
	}
}
