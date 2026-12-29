package com.crashcushion.mixin;

import com.crashcushion.CrashCushion;
import com.crashcushion.guard.EntityGuard;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A second place to notice removals. If the one in ClientPacketListener is missing, entities that are
// already gone would still spawn from the queue and never leave.
@Mixin(ClientboundRemoveEntitiesPacket.class)
public abstract class RemoveEntitiesPacketMixin {
	@Inject(method = "handle(Lnet/minecraft/network/protocol/game/ClientGamePacketListener;)V", at = @At("HEAD"))
	private void crashcushion$remove(ClientGamePacketListener listener, CallbackInfo ci) {
		if (!CrashCushion.onClientThread()) return;
		ClientboundRemoveEntitiesPacket packet = (ClientboundRemoveEntitiesPacket) (Object) this;
		packet.entityIds().forEach(EntityGuard::onRemove);
	}
}
