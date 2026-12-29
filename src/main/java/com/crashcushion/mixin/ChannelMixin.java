package com.crashcushion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.audio.Channel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Channel.class)
public abstract class ChannelMixin {
	// One second of sound. The file says how much that is, and 2 GB closes the sound thread.
	// The best normal ones, 192 kHz in stereo, need under 1 MB.
	@ModifyReturnValue(method = "calculateBufferSize", at = @At("RETURN"))
	private static int crashcushion$limit(int bytes) {
		return Math.clamp(bytes, 1024, 1 << 20);
	}
}
