package com.crashcushion.mixin;

import com.crashcushion.Config;
import com.crashcushion.guard.BlockEntityGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SpawnData;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawner;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerState;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerStateData;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// the same as BaseSpawnerMixin, trial spawners have their own code for it
@Mixin(TrialSpawnerStateData.class)
public abstract class TrialSpawnerMixin implements BlockEntityGuard.SpawnerMob {
	@Shadow private @Nullable Entity displayEntity;
	@Shadow Optional<SpawnData> nextSpawnData;
	@Unique private @Nullable SpawnData crashcushion$failed;

	@Override
	public @Nullable Entity crashcushion$mob() {
		return this.displayEntity;
	}

	@Override
	public boolean crashcushion$hasFailed() {
		return this.crashcushion$failed != null && this.crashcushion$failed == this.nextSpawnData.orElse(null);
	}

	@ModifyExpressionValue(method = "getOrCreateDisplayEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/SpawnData;getEntityToSpawn()Lnet/minecraft/nbt/CompoundTag;"))
	private CompoundTag crashcushion$withoutPile(CompoundTag mob) {
		return BlockEntityGuard.withoutPile(mob);
	}

	@WrapMethod(method = "getOrCreateDisplayEntity")
	private @Nullable Entity crashcushion$tryOnce(TrialSpawner spawner, Level level, TrialSpawnerState state, Operation<Entity> original) {
		if (!Config.blockEntityGuard || !level.isClientSide() || !state.hasSpinningMob()) return original.call(spawner, level, state);
		if (this.crashcushion$hasFailed()) return null;
		Entity entity = original.call(spawner, level, state);
		this.crashcushion$failed = entity == null ? this.nextSpawnData.orElse(null) : null;
		return entity;
	}
}
