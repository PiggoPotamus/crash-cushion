package com.crashcushion.mixin.entity;

import com.crashcushion.guard.resource.PackLimits;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Each layer draws the whole armor again. Vanilla has two at most.
@Mixin(EquipmentClientInfo.class)
public abstract class EquipmentLayersMixin {
	@ModifyExpressionValue(
		method = "<clinit>",
		at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/Codec;listOf()Lcom/mojang/serialization/Codec;", ordinal = 0)
	)
	private static Codec<List<EquipmentClientInfo.Layer>> crashcushion$limit(Codec<List<EquipmentClientInfo.Layer>> list) {
		return PackLimits.start(list, 32);
	}
}
