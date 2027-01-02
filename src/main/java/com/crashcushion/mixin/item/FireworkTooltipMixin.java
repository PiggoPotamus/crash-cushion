package com.crashcushion.mixin.item;

import com.crashcushion.CrashCushion;
import com.crashcushion.config.Config;
import com.crashcushion.guard.item.ItemGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.item.component.FireworkExplosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// All color names go in one line, ItemStackTooltipMixin only sees it when it's done
@Mixin(FireworkExplosion.class)
public abstract class FireworkTooltipMixin {
	@ModifyExpressionValue(method = "appendColors", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/ints/IntList;size()I"))
	private static int crashcushion$fewColors(int colors) {
		return Config.textGuard && CrashCushion.onClientThread() ? Math.min(colors, ItemGuard.MAX_COLORS) : colors;
	}
}
