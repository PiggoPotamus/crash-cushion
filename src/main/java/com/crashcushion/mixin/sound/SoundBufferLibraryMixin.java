package com.crashcushion.mixin.sound;

import com.crashcushion.guard.resource.PackLimits;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.io.InputStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// see PackLimits
@Mixin(SoundBufferLibrary.class)
public abstract class SoundBufferLibraryMixin {
	@ModifyExpressionValue(
		method = "lambda$getStream$0",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/server/packs/resources/ResourceProvider;open(Lnet/minecraft/resources/Identifier;)Ljava/io/InputStream;"
		)
	)
	private InputStream crashcushion$longSound(InputStream file, Identifier id, boolean looping) {
		return looping ? file : PackLimits.music(file);
	}

	@Inject(method = "clear", at = @At("HEAD"))
	private void crashcushion$clear(CallbackInfo ci) {
		PackLimits.forgetSounds();
	}
}
