package com.crashcushion.mixin.network;

import com.crashcushion.guard.entity.EntityQueue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.network.protocol.common.ClientCommonPacketListener;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import org.spongepowered.asm.mixin.Mixin;

// see EntityQueue.payload
@Mixin(ClientboundCustomPayloadPacket.class)
public abstract class CustomPayloadPacketMixin {
	@WrapMethod(method = "handle(Lnet/minecraft/network/protocol/common/ClientCommonPacketListener;)V")
	private void crashcushion$payload(ClientCommonPacketListener listener, Operation<Void> original) {
		EntityQueue.payload(() -> original.call(listener));
	}
}
