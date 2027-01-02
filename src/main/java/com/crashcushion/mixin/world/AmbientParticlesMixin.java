package com.crashcushion.mixin.world;

import com.crashcushion.guard.resource.PackLimits;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.world.attribute.AmbientParticle;
import net.minecraft.world.attribute.AttributeTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// The game goes through all of these over 1000 times a tick. Vanilla biomes have one.
@Mixin(AttributeTypes.class)
public interface AmbientParticlesMixin {
	@ModifyExpressionValue(
		method = "<clinit>",
		at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/Codec;listOf()Lcom/mojang/serialization/Codec;")
	)
	private static Codec<List<AmbientParticle>> crashcushion$limit(Codec<List<AmbientParticle>> list) {
		return PackLimits.start(list, 100);
	}
}
