package com.crashcushion.mixin.block;

import com.crashcushion.CrashCushion;
import com.crashcushion.guard.block.BlockEntityDrawing;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.SpawnData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// Each spawner keeps the data of its mob as long as you're near it, and thousands of riders take a few MB.
@Mixin(SpawnData.class)
public abstract class SpawnDataMixin {
	@ModifyVariable(
		method = "<init>(Lnet/minecraft/nbt/CompoundTag;Ljava/util/Optional;Ljava/util/Optional;)V",
		at = @At("HEAD"),
		argsOnly = true
	)
	private static CompoundTag crashcushion$withoutPile(CompoundTag mob) {
		return CrashCushion.onClientThread() ? BlockEntityDrawing.withoutPile(mob) : mob;
	}
}
