package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.RenderReset;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 26.4 doesn't close its main render pass if something throws in it. There's only ever one open.
@Mixin(FrontendCommandEncoder.class)
public abstract class RecoverPassMixin {
	@ModifyReturnValue(
		method = "createRenderPass(Lcom/mojang/renderpearl/api/commands/RenderPassDescriptor;)Lcom/mojang/renderpearl/api/commands/RenderPass;",
		at = @At("RETURN")
	)
	private RenderPass crashcushion$remember(RenderPass pass) {
		RenderReset.lastPass = pass;
		return pass;
	}
}
