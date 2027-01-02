package com.crashcushion.mixin.entity;

import com.crashcushion.guard.entity.CrowdGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;

// see CrowdGuard
@Mixin(ClientLevel.class)
public abstract class CrowdTickMixin {
	@WrapMethod(method = "tickEntities")
	private void crashcushion$tickEntities(Operation<Void> original) {
		CrowdGuard.tick(original::call);
	}
}
