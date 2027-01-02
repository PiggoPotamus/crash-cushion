package com.crashcushion.mixin.particle;

import com.crashcushion.guard.particle.ParticleGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.particle.Particle;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Vanilla looks at every block in the box a particle crosses, up to 195000 for one that does 99 blocks a tick.
@Mixin(Particle.class)
public abstract class ParticleMixin {
	@ModifyExpressionValue(
		method = "move",
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/particle/Particle;hasPhysics:Z", opcode = Opcodes.GETFIELD)
	)
	private boolean crashcushion$fast(boolean hasPhysics, double xa, double ya, double za) {
		return hasPhysics && ParticleGuard.collides(xa, ya, za);
	}
}
