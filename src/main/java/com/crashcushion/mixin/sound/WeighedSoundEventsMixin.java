package com.crashcushion.mixin.sound;

import com.crashcushion.config.Config;
import com.crashcushion.guard.resource.PackLoopGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.client.sounds.Weighted;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

// see PackLoopGuard
@Mixin(WeighedSoundEvents.class)
public abstract class WeighedSoundEventsMixin {
	@Shadow @Final private List<Weighted<Sound>> list;

	@WrapMethod(method = "getWeight")
	private int crashcushion$weight(Operation<Integer> original) {
		if (!Config.packFixes) return original.call();
		try {
			// too high wraps around to a negative one, which crashes. 0 plays nothing
			return PackLoopGuard.enterSounds(list.size()) ? Math.max(0, original.call()) : 0;
		} finally {
			PackLoopGuard.leaveSounds();
		}
	}

	// one that contains itself would pick itself forever
	@WrapMethod(method = "getSound(Lnet/minecraft/util/RandomSource;)Lnet/minecraft/client/resources/sounds/Sound;")
	private Sound crashcushion$pick(RandomSource random, Operation<Sound> original) {
		if (!Config.packFixes) return original.call(random);
		try {
			if (!PackLoopGuard.enterSounds(list.size())) return SoundManager.EMPTY_SOUND;
			Sound sound = original.call(random);
			// events copy what they get from each other, and the game would try to play a copy of the empty one
			return sound.getLocation().equals(SoundManager.EMPTY_SOUND.getLocation()) ? SoundManager.EMPTY_SOUND : sound;
		} finally {
			PackLoopGuard.leaveSounds();
		}
	}

	@WrapMethod(method = "preloadIfRequired")
	private void crashcushion$preload(SoundEngine engine, Operation<Void> original) {
		if (!Config.packFixes) {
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
