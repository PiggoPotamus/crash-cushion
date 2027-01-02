package com.crashcushion.mixin.block;

import com.crashcushion.config.Config;
import com.crashcushion.guard.block.BlockEntityDrawing;
import com.crashcushion.guard.text.TextGuard;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.block.entity.SignText;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// see BlockEntityDrawing.drawSignText
@Mixin(SignText.class)
public abstract class SignTextMixin implements BlockEntityDrawing.Letters {
	@Unique private int crashcushion$letters;
	@Unique private int crashcushion$countedFor = -1;
	@Unique private int crashcushion$settings = Config.textVersion;
	@Shadow private FormattedCharSequence @Nullable [] renderMessages;

	// Vanilla keeps the lines, also when they are our warning.
	@Unique
	private void crashcushion$checkSettings() {
		if (crashcushion$settings == Config.textVersion) return;
		crashcushion$settings = Config.textVersion;
		crashcushion$countedFor = -1;
		renderMessages = null;
	}

	@Inject(method = "getRenderMessages", at = @At("HEAD"))
	private void crashcushion$newSettings(CallbackInfoReturnable<FormattedCharSequence[]> cir) {
		crashcushion$checkSettings();
	}

	@Override
	public int crashcushion$letters(boolean filtered) {
		crashcushion$checkSettings();
		int now = TextGuard.fontVersion * 2 + (filtered ? 1 : 0);
		if (crashcushion$countedFor != now) crashcushion$letters = BlockEntityDrawing.letters((SignText) (Object) this, filtered);
		crashcushion$countedFor = now;
		return crashcushion$letters;
	}
}
