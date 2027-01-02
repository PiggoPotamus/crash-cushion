package com.crashcushion.mixin.particle;

import com.crashcushion.guard.particle.ParticleGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import it.unimi.dsi.fastutil.ints.IntList;
import org.spongepowered.asm.mixin.Mixin;

// Firework sparks spawn locally, outside the packet budget.
@Mixin(targets = "net.minecraft.client.particle.FireworkParticles$Starter")
public abstract class FireworkStarterMixin {
	@WrapMethod(method = "createParticle")
	private void crashcushion$sparkBudget(double x, double y, double z, double xa, double ya, double za, IntList colors,
			IntList fadeColors, boolean trail, boolean twinkle, Operation<Void> original) {
		if (ParticleGuard.allowSpark()) original.call(x, y, z, xa, ya, za, colors, fadeColors, trail, twinkle);
	}

	@WrapMethod(method = "createParticleBall")
	private void crashcushion$ball(double baseSpeed, int steps, IntList colors, IntList fadeColors, boolean trail,
			boolean twinkle, Operation<Void> original) {
		if (ParticleGuard.allowExplosion()) original.call(baseSpeed, steps, colors, fadeColors, trail, twinkle);
	}

	@WrapMethod(method = "createParticleShape")
	private void crashcushion$shape(double baseSpeed, double[][] coords, IntList colors, IntList fadeColors,
			boolean trail, boolean twinkle, boolean flat, Operation<Void> original) {
		if (ParticleGuard.allowExplosion()) original.call(baseSpeed, coords, colors, fadeColors, trail, twinkle, flat);
	}

	@WrapMethod(method = "createParticleBurst")
	private void crashcushion$burst(IntList colors, IntList fadeColors, boolean trail, boolean twinkle, Operation<Void> original) {
		if (ParticleGuard.allowExplosion()) original.call(colors, fadeColors, trail, twinkle);
	}
}
