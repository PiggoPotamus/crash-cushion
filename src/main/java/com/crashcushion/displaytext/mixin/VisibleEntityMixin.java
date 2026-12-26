package com.crashcushion.displaytext.mixin;

import com.crashcushion.displaytext.OffScreen;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelExtractor.class)
public class VisibleEntityMixin {
	/** before the limits for text displays, so hidden ones don't use them up */
	@WrapOperation(method = "isEntityVisible", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;shouldRender(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDDF)Z"))
	private boolean displaytext$offScreen(EntityRenderDispatcher dispatcher, Entity entity, Frustum frustum, double camX, double camY, double camZ, float partialTicks, Operation<Boolean> original) {
		return original.call(dispatcher, entity, frustum, camX, camY, camZ, partialTicks)
				&& !(entity instanceof Display.TextDisplay display && OffScreen.hides(display, frustum, camX, camY, camZ, partialTicks));
	}
}
