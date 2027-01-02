package com.crashcushion.mixin.screen;

import com.crashcushion.CrashCushion;
import com.crashcushion.guard.screen.CachedList;
import net.minecraft.world.scores.ScoreAccess;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Tells CachedList that a score changed. Your own world has one of these on its server too, that one doesn't count.
@Mixin(Scoreboard.class)
public abstract class ScoreboardMixin {
	// the client uses this one directly, and only the name would mean the other one
	@Inject(
		method = "getOrCreatePlayerScore(Lnet/minecraft/world/scores/ScoreHolder;Lnet/minecraft/world/scores/Objective;Z)Lnet/minecraft/world/scores/ScoreAccess;",
		at = @At("HEAD")
	)
	private void crashcushion$scoreSet(CallbackInfoReturnable<ScoreAccess> cir) {
		if (CrashCushion.onClientThread()) CachedList.SIDEBAR.changed();
	}

	@Inject(method = {"resetSinglePlayerScore", "resetAllPlayerScores"}, at = @At("HEAD"))
	private void crashcushion$scoreReset(CallbackInfo ci) {
		if (CrashCushion.onClientThread()) CachedList.SIDEBAR.changed();
	}
}
