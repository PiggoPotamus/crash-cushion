package com.crashcushion.mixin.network;

import com.crashcushion.config.Config;
import com.crashcushion.guard.item.NestingGuard;
import com.crashcushion.guard.recover.FreezeGuard;
import com.google.common.util.concurrent.ExecutionError;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Vanilla only disconnects you for an exception in a packet, but something nested too deeply is an error, and those
// close the game. Here the packet is skipped, or only disconnects you if recovering is off.
@Mixin(targets = "net.minecraft.network.PacketProcessor$ListenerAndPacket")
public abstract class PacketStackMixin {
	@WrapOperation(
		method = "handle",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/Packet;handle(Lnet/minecraft/network/PacketListener;)V")
	)
	private void crashcushion$onlyDisconnect(Packet<?> packet, PacketListener listener, Operation<Void> original) {
		try {
			FreezeGuard.packet(packet, () -> original.call(packet, listener));
		} catch (StackOverflowError | ExecutionError e) {
			if (!Config.vanillaCrashFixes || !NestingGuard.outOfStack(e)) throw e;
			throw new NestingGuard.TooDeep(e);
		}
	}
}
