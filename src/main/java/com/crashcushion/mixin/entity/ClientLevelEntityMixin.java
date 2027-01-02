package com.crashcushion.mixin.entity;

import com.crashcushion.guard.entity.EntityQueue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// see EntityQueue.payload
@Mixin(ClientLevel.class)
public abstract class ClientLevelEntityMixin {
	@ModifyReturnValue(method = "getEntity(I)Lnet/minecraft/world/entity/Entity;", at = @At("RETURN"))
	private @Nullable Entity crashcushion$waiting(@Nullable Entity entity, int id) {
		return entity != null ? entity : EntityQueue.findForPayload((ClientLevel) (Object) this, id);
	}
}
