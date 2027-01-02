package com.crashcushion.mixin.screen;

import com.crashcushion.guard.resource.PackLimits;
import java.util.List;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

// see ServerPackMixin
@Mixin(targets = "net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl$PackConfirmScreen")
public abstract class PackQuestionMixin implements PackLimits.Question {
	@Shadow @Final private List<?> requests;

	@Override
	public int crashcushion$packs() {
		return this.requests.size();
	}
}
