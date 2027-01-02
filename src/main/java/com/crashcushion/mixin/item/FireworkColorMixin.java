package com.crashcushion.mixin.item;

import com.crashcushion.config.Config;
import com.crashcushion.guard.item.ItemGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.color.item.Firework;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Same as PotionColorMixin, for firework stars
@Mixin(Firework.class)
public abstract class FireworkColorMixin {
	@ModifyExpressionValue(method = "calculate", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/ints/IntList;size()I"))
	private int crashcushion$fewColors(int colors) {
		return Config.itemFixes ? Math.min(colors, ItemGuard.MAX_COLORS) : colors;
	}
}
