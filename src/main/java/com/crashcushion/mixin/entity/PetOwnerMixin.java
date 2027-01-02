package com.crashcushion.mixin.entity;

import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// A pet is on the team of its owner, and pets can own each other. The game went through all of them for
// each pet, every frame.
@Mixin(TamableAnimal.class)
public abstract class PetOwnerMixin {
	@Unique private static final int MAX_OWNERS = 16;

	@WrapOperation(
		method = {"getTeam", "considersEntityAsAlly"},
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/entity/TamableAnimal;getRootOwner()Lnet/minecraft/world/entity/LivingEntity;"
		)
	)
	private @Nullable LivingEntity crashcushion$fewOwners(TamableAnimal pet, Operation<LivingEntity> original) {
		if (!Config.vanillaCrashFixes || !pet.level().isClientSide()) return original.call(pet);
		LivingEntity owner = pet.getOwner();
		for (int i = 0; i < MAX_OWNERS && owner instanceof OwnableEntity next; i++) owner = next.getOwner();
		return owner instanceof OwnableEntity ? null : owner; // null for a circle, like the game does
	}
}
