package com.crashcushion.mixin.world;

import com.crashcushion.config.Config;
import net.minecraft.client.resources.sounds.BiomeAmbientSoundsHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// MC-302194: a biome whose mood sound has a negative block_search_extent crashes everyone in it
// ("Bound must be positive").
@Mixin(BiomeAmbientSoundsHandler.class)
public abstract class BiomeAmbientSoundsHandlerMixin {
	@ModifyArg(method = "lambda$tick$1", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I"))
	private int crashcushion$positiveBound(int bound) {
		return Config.vanillaCrashFixes ? Math.max(1, bound) : bound;
	}
}
