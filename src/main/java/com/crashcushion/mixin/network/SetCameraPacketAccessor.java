package com.crashcushion.mixin.network;

import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientboundSetCameraPacket.class)
public interface SetCameraPacketAccessor {
	@Accessor("cameraId") int crashcushion$cameraId();
}
