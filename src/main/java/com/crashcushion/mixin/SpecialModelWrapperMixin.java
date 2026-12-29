package com.crashcushion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.crashcushion.guard.BannerGuard;
import com.crashcushion.guard.ItemGuard;
import net.minecraft.client.renderer.item.SpecialModelWrapper;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// banner and shield items, wherever they're drawn: slots, hands, item displays, frames, dropped
@Mixin(SpecialModelWrapper.class)
public abstract class SpecialModelWrapperMixin {
	@ModifyExpressionValue(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/special/SpecialModelRenderer;extractArgument(Lnet/minecraft/world/item/ItemStack;)Ljava/lang/Object;"))
	private Object crashcushion$limitBannerLayers(Object argument, @Local(argsOnly = true) ItemDisplayContext context) {
		return BannerGuard.forItem(argument, context);
	}

	@Shadow @Final private SpecialModelRenderer<?> specialRenderer;

	@ModifyArg(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;appendModelIdentityElement(Ljava/lang/Object;)V", ordinal = 2))
	private Object crashcushion$onlyWhatIsDrawn(Object argument) {
		return ItemGuard.icon(specialRenderer, argument);
	}
}
