package com.crashcushion.mixin;

import com.crashcushion.Config;
import com.crashcushion.guard.PackLoopGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.client.sounds.Weighted;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

// see PackLoopGuard
@Mixin(WeighedSoundEvents.class)
public abstract class WeighedSoundEventsMixin {
	@Shadow @Final private List<Weighted<Sound>> list;

	@WrapMethod(method = "getWeight")
	private int crashcushion$weight(Operation<Integer> original) {
		if (!Config.vanillaCrashFixes) return original.call();
		try {
			// too high wraps around to a negative one, which crashes. 0 plays nothing
			return PackLoopGuard.enterSounds(list.size()) ? Math.max(0, original.call()) : 0;
		} finally {
			PackLoopGuard.leaveSounds();
		}
	}

	@WrapMethod(method = "preloadIfRequired")
	private void crashcushion$preload(SoundEngine engine, Operation<Void> original) {
		if (!Config.vanillaCrashFixes) {
			original.call(engine);
			return;
		}
		try {
			if (PackLoopGuard.enterSounds(list.size())) original.call(engine);
		} finally {
			PackLoopGuard.leaveSounds();
		}
	}
}
