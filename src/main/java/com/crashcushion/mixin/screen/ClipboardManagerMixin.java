package com.crashcushion.mixin.screen;

import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.ClipboardManager;
import java.nio.ByteBuffer;
import org.lwjgl.sdl.SDLClipboard;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// MC-313113: the text to copy is put on a small fixed-size stack, so copying a lot of it (a long chat
// message, a big command) crashes with "Out of stack space". Use normal memory for long text.
@Mixin(ClipboardManager.class)
public abstract class ClipboardManagerMixin {
	@Unique private static final int FITS_ON_STACK = 4096;

	@WrapOperation(
		method = "setClipboard",
		at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDLClipboard;SDL_SetClipboardText(Ljava/lang/CharSequence;)Z", remap = false)
	)
	private boolean crashcushion$copyLongText(CharSequence text, Operation<Boolean> original) {
		if (text.length() <= FITS_ON_STACK || !Config.vanillaCrashFixes) return original.call(text);
		ByteBuffer buffer = MemoryUtil.memUTF8(text, true);
		try {
			return SDLClipboard.SDL_SetClipboardText(buffer);
		} finally {
			MemoryUtil.memFree(buffer);
		}
	}
}
