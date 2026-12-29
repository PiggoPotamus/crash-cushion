package com.crashcushion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.crashcushion.Config;
import com.crashcushion.guard.BlockEntityGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SpawnData;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// A spawner whose mob can't be made (unknown id, broken data) tries again every frame and logs a
// warning each time. One try per spawn data is enough.
@Mixin(BaseSpawner.class)
public abstract class BaseSpawnerMixin implements BlockEntityGuard.SpawnerMob {
	@Shadow private @Nullable Entity displayEntity;
	@Shadow private @Nullable SpawnData nextSpawnData;
	@Unique private @Nullable SpawnData crashcushion$failed;

	@Override
	public @Nullable Entity crashcushion$mob() {
		return this.displayEntity;
	}

	@Override
	public boolean crashcushion$hasFailed() {
		return this.crashcushion$failed != null && this.crashcushion$failed == this.nextSpawnData;
	}

	@ModifyExpressionValue(method = "getOrCreateDisplayEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/SpawnData;getEntityToSpawn()Lnet/minecraft/nbt/CompoundTag;"))
	private CompoundTag crashcushion$withoutPile(CompoundTag mob) {
		return BlockEntityGuard.withoutPile(mob);
	}

	@WrapMethod(method = "getOrCreateDisplayEntity")
	private @Nullable Entity crashcushion$tryOnce(Level level, BlockPos pos, Operation<Entity> original) {
		if (!Config.blockEntityGuard || !level.isClientSide()) return original.call(level, pos);
		if (this.crashcushion$hasFailed()) return null;
		Entity entity = original.call(level, pos);
		this.crashcushion$failed = entity == null ? this.nextSpawnData : null;
		return entity;
	}
}
