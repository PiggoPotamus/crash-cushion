package com.crashcushion.mixin.screen;

import com.crashcushion.config.Config;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DialogScreen.class)
public abstract class DialogScreenMixin extends Screen {
	@Shadow @Final private Screen previousScreen;
	@Shadow private Button warningButton;
	@Unique private Button crashcushion$forceClose;
	@Unique private Button crashcushion$toggle;

	protected DialogScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void crashcushion$addButtons(CallbackInfo ci) {
		if (!Config.dialogButtons) return;
		crashcushion$forceClose = addRenderableWidget(Button.builder(Component.translatable("crashcushion.close"),
				button -> minecraft.gui.setScreen(previousScreen))
			.size(88, 20)
			.tooltip(Tooltip.create(Component.translatable("crashcushion.close_help")))
			.build());

		crashcushion$toggle = addRenderableWidget(Button.builder(crashcushion$toggleLabel(), button -> {
				Config.allowDialogs = !Config.allowDialogs;
				Config.save();
				button.setMessage(crashcushion$toggleLabel());
			})
			.size(110, 20)
			.tooltip(Tooltip.create(Component.translatable("crashcushion.toggle_help")))
			.build());

		crashcushion$placeButtons();
	}

	// resizing the window doesn't call init again on this screen
	@Inject(method = "repositionElements", at = @At("TAIL"))
	private void crashcushion$reposition(CallbackInfo ci) {
		crashcushion$placeButtons();
	}

	@Unique
	private void crashcushion$placeButtons() {
		if (crashcushion$toggle == null) return; // turned off, or the game asks before they're made
		crashcushion$forceClose.setPosition(4, 4);
		crashcushion$toggle.setPosition(width - 4 - crashcushion$toggle.getWidth(), 4);
		// with a long title it's in the same corner, and would get the clicks
		if (warningButton.getRectangle().overlaps(crashcushion$toggle.getRectangle())) {
			warningButton.setX(crashcushion$toggle.getX() - 4 - warningButton.getWidth());
		}
	}

	@Unique
	private static Component crashcushion$toggleLabel() {
		return Component.translatable("crashcushion.dialogs").append(Config.allowDialogs
			? Component.translatable("crashcushion.on").withStyle(ChatFormatting.GREEN)
			: Component.translatable("crashcushion.off").withStyle(ChatFormatting.RED));
	}
}
