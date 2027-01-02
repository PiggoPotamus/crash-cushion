package com.crashcushion.mixin.item;

import com.crashcushion.CrashCushion;
import com.crashcushion.config.Config;
import com.crashcushion.guard.item.ItemGuard;
import com.google.common.collect.Iterables;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.PotionContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// The color is mixed from all effects again for each potion drawn and each item particle
@Mixin(PotionContents.class)
public abstract class PotionColorMixin {
	@ModifyVariable(method = "getColorOptional", at = @At("HEAD"), argsOnly = true)
	private static Iterable<MobEffectInstance> crashcushion$fewEffects(Iterable<MobEffectInstance> effects) {
		return Config.itemFixes && CrashCushion.onClientThread() ? Iterables.limit(effects, ItemGuard.MAX_COLORS) : effects;
	}
}
