package com.crashcushion.mixin.network;

import com.crashcushion.guard.network.CommandGuard;
import com.mojang.brigadier.tree.RootCommandNode;
import java.util.List;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Commands can still be typed and sent without the list, only the suggestions are gone.
@Mixin(ClientboundCommandsPacket.class)
public abstract class CommandsPacketMixin {
	@Shadow @Final private int rootIndex;
	@Shadow @Final private List<?> entries;

	@Inject(method = "getRoot", at = @At("HEAD"), cancellable = true)
	private void crashcushion$checkTree(CallbackInfoReturnable<RootCommandNode<?>> cir) {
		if (CommandGuard.tooComplex(entries, rootIndex)) cir.setReturnValue(new RootCommandNode<>());
	}
}
