package com.crashcushion.mixin.block;

import com.crashcushion.guard.block.BlockEntityDrawing;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.blockentity.TheEndGatewayRenderer;
import net.minecraft.client.renderer.blockentity.state.EndGatewayRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// every freshly placed gateway draws a beam to build height for 10 seconds
@Mixin(TheEndGatewayRenderer.class)
public abstract class TheEndGatewayRendererMixin {
	@Inject(
		method = "extractRenderState(Lnet/minecraft/world/level/block/entity/TheEndGatewayBlockEntity;Lnet/minecraft/client/renderer/blockentity/state/EndGatewayRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
		at = @At("TAIL")
	)
	private void crashcushion$beams(CallbackInfo ci, @Local(argsOnly = true) EndGatewayRenderState state) {
		if (state.height > 0 && !BlockEntityDrawing.drawBeam()) state.height = 0;
	}
}
