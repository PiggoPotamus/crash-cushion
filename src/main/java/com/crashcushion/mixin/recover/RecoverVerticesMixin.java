package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.FreezeGuard;
import net.minecraft.client.renderer.StagedVertexBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// see FreezeGuard. Everything but chunks asks for this before writing vertices
@Mixin(StagedVertexBuffer.class)
public abstract class RecoverVerticesMixin {
	@Inject(method = "getVertexBuilder", at = @At("HEAD"))
	private void crashcushion$check(CallbackInfoReturnable<Object> cir) {
		FreezeGuard.check();
	}
}
