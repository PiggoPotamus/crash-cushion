package com.crashcushion.mixin.network;

import com.crashcushion.guard.network.CommandGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.network.protocol.game.ClientboundCommandsPacket$Entry")
public interface CommandEntryAccessor extends CommandGuard.Entry {
	@Override
	@Accessor("flags") int crashcushion$flags();
	@Override
	@Accessor("redirect") int crashcushion$redirect();
	@Override
	@Accessor("children") int[] crashcushion$children();
}
