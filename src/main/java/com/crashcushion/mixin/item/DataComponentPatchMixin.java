package com.crashcushion.mixin.item;

import com.crashcushion.guard.item.NestingGuard;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// see NestingGuard. Every item in a packet reads its components with this, also the ones inside other items.
@Mixin(DataComponentPatch.class)
public abstract class DataComponentPatchMixin {
	@ModifyReturnValue(method = "createStreamCodec", at = @At("RETURN"))
	private static StreamCodec<RegistryFriendlyByteBuf, DataComponentPatch> crashcushion$limitNesting(StreamCodec<RegistryFriendlyByteBuf, DataComponentPatch> codec) {
		return NestingGuard.limit(codec);
	}
}
