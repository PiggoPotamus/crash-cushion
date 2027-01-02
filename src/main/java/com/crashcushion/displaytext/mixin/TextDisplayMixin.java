package com.crashcushion.displaytext.mixin;

import com.crashcushion.config.Config;
import com.crashcushion.displaytext.FontVersion;
import com.crashcushion.displaytext.TextCache;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Display;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Display.TextDisplay.class)
public class TextDisplayMixin implements TextCache.Holder, TextCache.Lines {
	@Shadow private Display.TextDisplay.@Nullable CachedInfo clientDisplayCache;
	@Shadow private Display.TextDisplay.@Nullable TextRenderState textRenderState;
	@Unique private @Nullable TextCache displaytext$cache;

	@Override
	public TextCache displaytext$cache() {
		if (displaytext$cache == null) {
			displaytext$cache = new TextCache();
		}
		return displaytext$cache;
	}

	@Override
	public void displaytext$cache(TextCache cache) {
		displaytext$cache = cache;
	}

	@Override
	public Display.TextDisplay.@Nullable CachedInfo displaytext$lines() {
		return clientDisplayCache;
	}

	@Inject(
		method = "cacheDisplay",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Display$TextDisplay$LineSplitter;split(Lnet/minecraft/network/chat/Component;I)Lnet/minecraft/world/entity/Display$TextDisplay$CachedInfo;"
		)
	)
	private void displaytext$split(CallbackInfoReturnable<Display.TextDisplay.CachedInfo> cir) {
		displaytext$cache().splitVersion = FontVersion.current;
	}

	/** Vanilla forgets the split lines on every update, even if only the position changed. */
	@WrapMethod(method = "updateRenderSubState")
	private void displaytext$keepLines(boolean shouldInterpolate, float progress, Operation<Void> original) {
		Display.TextDisplay.CachedInfo lines = clientDisplayCache;
		Display.TextDisplay.TextRenderState before = textRenderState;
		original.call(shouldInterpolate, progress);
		Display.TextDisplay.TextRenderState now = textRenderState;

		if (Config.optimiseTextDisplays && lines != null && before != null && now != null
			&& displaytext$cache().splitVersion == FontVersion.current
				&& before.lineWidth() == now.lineWidth() && before.text().equals(now.text())) {
			clientDisplayCache = lines;
		}
	}
}
