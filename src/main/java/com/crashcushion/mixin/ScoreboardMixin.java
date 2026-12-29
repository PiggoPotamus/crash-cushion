package com.crashcushion.mixin;

import com.crashcushion.CrashCushion;
import com.crashcushion.guard.CachedList;
import net.minecraft.world.scores.ScoreAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.scores.Scoreboard;

// Mark the sidebar cache (CachedList) stale whenever a client-side score changes. The same
// class runs on the integrated server, so only count changes made on the client thread.
@Mixin(Scoreboard.class)
public abstract class ScoreboardMixin {
	// the client uses this one directly, and only the name would mean the other one
	@Inject(method = "getOrCreatePlayerScore(Lnet/minecraft/world/scores/ScoreHolder;Lnet/minecraft/world/scores/Objective;Z)Lnet/minecraft/world/scores/ScoreAccess;", at = @At("HEAD"))
	private void crashcushion$scoreSet(CallbackInfoReturnable<ScoreAccess> cir) {
		if (CrashCushion.onClientThread()) CachedList.SIDEBAR.changed();
	}

	@Inject(method = {"resetSinglePlayerScore", "resetAllPlayerScores"}, at = @At("HEAD"))
	private void crashcushion$scoreReset(CallbackInfo ci) {
		if (CrashCushion.onClientThread()) CachedList.SIDEBAR.changed();
	}
}
