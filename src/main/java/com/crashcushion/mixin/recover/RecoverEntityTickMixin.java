package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.Broken;
import com.crashcushion.guard.recover.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

// see FreezeGuard
@Mixin(ClientLevel.class)
public abstract class RecoverEntityTickMixin {
	@WrapMethod(method = "tickNonPassenger")
	private void crashcushion$tick(Entity entity, Operation<Void> original) {
		FreezeGuard.check();
		FreezeGuard.game(() -> Broken.entity(entity), () -> original.call(entity));
	}

	@WrapMethod(method = "tickPassenger")
	private void crashcushion$tickPassenger(Entity vehicle, Entity entity, Operation<Void> original) {
		FreezeGuard.check();
		FreezeGuard.game(() -> Broken.entity(entity), () -> original.call(vehicle, entity));
	}
}
