package com.crashcushion.mixin.network;

import com.crashcushion.guard.item.PredicateGuard;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(NbtUtils.class)
public abstract class NbtUtilsMixin {
	// nothing there never matches, so it's done quickly
	@ModifyVariable(method = "compareNbt", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private static @Nullable Tag crashcushion$limit(@Nullable Tag actual) {
		return PredicateGuard.tooMany() ? null : actual;
	}
}
