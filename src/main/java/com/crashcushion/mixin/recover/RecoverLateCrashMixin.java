package com.crashcushion.mixin.recover;

import com.crashcushion.config.Config;
import com.crashcushion.guard.recover.FreezeGuard;
import java.util.function.Supplier;
import net.minecraft.CrashReport;
import net.minecraft.ReportedException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.util.thread.BlockableEventLoop;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Errors from other threads wait here and are thrown before every task. They're never taken out, so the same
// one used up every attempt, and no task could run anymore, not even the one that goes back to the menu.
// In singleplayer the world itself may have crashed, and that can't be recovered.
@Mixin(BlockableEventLoop.class)
public abstract class RecoverLateCrashMixin {
	@Shadow private static volatile Supplier<CrashReport> delayedCrash;

	@Inject(method = "throwDelayedException", at = @At("HEAD"))
	private void crashcushion$onlyOnce(CallbackInfo ci) {
		Supplier<CrashReport> crash = delayedCrash;
		if (crash == null || !Config.recoverRendering || !((Object) this instanceof Minecraft mc)) return;
		CrashReport report = crash.get();
		boolean chunk = report.getTitle().equals("Batching sections") || crashcushion$inChunk(report.getException(), 0);
		if (mc.level == null && !chunk || mc.hasSingleplayerServer()) return;
		delayedCrash = null;
		ReportedException error = new ReportedException(report);
		// While leaving nothing would catch it, and that world is gone anyway.
		boolean gone = mc.level == null || mc.getConnection() != null && !mc.getConnection().getConnection().isConnected();
		if (gone && FreezeGuard.skip(error)) return;
		throw error;
	}

	// the game often gives it another title
	@Unique
	private static boolean crashcushion$inChunk(@Nullable Throwable error, int depth) {
		if (error == null || depth > 5) return false;
		for (StackTraceElement call : error.getStackTrace()) {
			if (call.getClassName().startsWith(SectionRenderDispatcher.class.getName())) return true;
		}
		for (Throwable other : error.getSuppressed()) if (crashcushion$inChunk(other, depth + 1)) return true;
		return crashcushion$inChunk(error.getCause(), depth + 1);
	}
}
