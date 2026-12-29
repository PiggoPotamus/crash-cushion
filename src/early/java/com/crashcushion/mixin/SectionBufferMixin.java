package com.crashcushion.mixin;

import com.crashcushion.guard.SectionSize;
import java.nio.ByteBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// How big the buffers for chunks really are, some graphics cards only get half.
@Mixin(targets = "com.mojang.blaze3d.vertex.UberGpuBuffer$UberGpuBufferStagingBuffer")
public abstract class SectionBufferMixin {
	@Shadow abstract ByteBuffer getStagingBuffer();

	@Inject(method = "create", at = @At("RETURN"))
	private static void crashcushion$size(CallbackInfoReturnable<?> cir) {
		SectionSize.made(((SectionBufferMixin) (Object) cir.getReturnValue()).getStagingBuffer().capacity());
	}
}
