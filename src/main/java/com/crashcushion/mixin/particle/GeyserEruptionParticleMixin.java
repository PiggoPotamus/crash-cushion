package com.crashcushion.mixin.particle;

import com.crashcushion.guard.particle.ParticleGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.particle.GeyserEruptionParticle;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// A geyser makes a particle for every water block above it, every tick. Vanilla geysers have 4,
// but /particle takes any number.
@Mixin(GeyserEruptionParticle.class)
public abstract class GeyserEruptionParticleMixin {
	@ModifyExpressionValue(
		method = "tick",
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/particle/GeyserEruptionParticle;waterBlocks:I", opcode = Opcodes.GETFIELD)
	)
	private int crashcushion$waterBlocks(int blocks) {
		return ParticleGuard.limitGeyser(blocks);
	}
}
