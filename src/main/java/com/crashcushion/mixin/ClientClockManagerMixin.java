package com.crashcushion.mixin;

import com.crashcushion.guard.ClockGuard;
import java.util.Map;
import net.minecraft.client.ClientClockManager;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.ClockNetworkState;
import net.minecraft.world.clock.WorldClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ClientClockManager.class)
public abstract class ClientClockManagerMixin {
	@ModifyVariable(method = "handleUpdates", at = @At("HEAD"), argsOnly = true)
	private Map<Holder<WorldClock>, ClockNetworkState> crashcushion$clocks(Map<Holder<WorldClock>, ClockNetworkState> updates) {
		return ClockGuard.filter(updates);
	}
}
