package com.crashcushion.mixin.item;

import com.crashcushion.guard.block.BannerGuard;
import com.crashcushion.guard.item.ItemGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.item.SpecialModelWrapper;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// banner and shield items, wherever they're drawn: slots, hands, item displays, frames, dropped
@Mixin(SpecialModelWrapper.class)
public abstract class SpecialModelWrapperMixin {
	@Shadow @Final private SpecialModelRenderer<?> specialRenderer;

	@ModifyExpressionValue(
		method = "update",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/special/SpecialModelRenderer;extractArgument(Lnet/minecraft/world/item/ItemStack;)Ljava/lang/Object;"
		)
	)
	private Object crashcushion$limitBannerLayers(Object argument, @Local(argsOnly = true) ItemStack item, @Local(argsOnly = true) ItemDisplayContext context) {
		return BannerGuard.forItem(argument, context, item.getCount());
	}

	@ModifyArg(
		method = "update",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;appendModelIdentityElement(Ljava/lang/Object;)V",
			ordinal = 2
		)
	)
	private Object crashcushion$onlyWhatIsDrawn(Object argument) {
		return ItemGuard.icon(specialRenderer, argument);
	}
}
