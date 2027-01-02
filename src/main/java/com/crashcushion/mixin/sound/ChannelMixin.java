package com.crashcushion.mixin.sound;

import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.audio.Channel;
import org.lwjgl.openal.AL10;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Channel.class)
public abstract class ChannelMixin {
	// A volume like 3e38 in /playsound, or one that isn't a number, leaves an error behind. The next sound takes it for
	// its own and doesn't start, and its place is lost. There are 255, so after a while there's no sound at all.
	@Inject(method = "create", at = @At("HEAD"))
	private static void crashcushion$forgetErrors(CallbackInfoReturnable<Channel> cir) {
		if (Config.vanillaCrashFixes) AL10.alGetError();
	}

	// One second of sound. The file says how much that is, and 2 GB closes the sound thread.
	// The best normal ones, 192 kHz in stereo, need under 1 MB.
	@ModifyReturnValue(method = "calculateBufferSize", at = @At("RETURN"))
	private static int crashcushion$limit(int bytes) {
		return Math.clamp(bytes, 1024, 1 << 20);
	}
}
