package com.crashcushion.mixin.render;

import com.crashcushion.guard.world.SectionSize;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.StagingBuffer;
import java.nio.ByteBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// How big the buffer for chunks really is, some graphics cards only get half.
@Mixin(StagingBuffer.class)
public abstract class SectionBufferMixin {
	@Shadow protected abstract ByteBuffer getWriteBuffer();

	@Inject(method = "create", at = @At("RETURN"))
	private static void crashcushion$size(CallbackInfoReturnable<StagingBuffer> cir, @Local(argsOnly = true) String name) {
		if (name.equals("Chunk")) SectionSize.made(((SectionBufferMixin) (Object) cir.getReturnValue()).getWriteBuffer().capacity());
	}
}
