package com.crashcushion.mixin;

import com.crashcushion.guard.BannerGuard;
import com.crashcushion.guard.BlockEntityGuard;
import com.crashcushion.guard.ConnectionGuard;
import com.crashcushion.Config;
import com.crashcushion.guard.EntityGuard;
import com.crashcushion.guard.FreezeGuard;
import com.crashcushion.guard.GlyphGuard;
import com.crashcushion.guard.TextDisplayGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.OutOfMemoryScreen;
import net.minecraft.network.PacketProcessor;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.concurrent.CompletableFuture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	// Pack discovery can block before the first frame with the loading overlay.
	@Inject(method = "reloadResourcePacks", at = @At("HEAD"))
	private void crashcushion$reload(CallbackInfoReturnable<CompletableFuture<Void>> cir) {
		if (((Minecraft) (Object) this).isSameThread()) ConnectionGuard.pauseMonitoring();
	}

	@Inject(method = "runTick", at = @At("HEAD"))
	private void crashcushion$frame(boolean advanceGameTime, CallbackInfo ci) {
		BlockEntityGuard.newFrame();
		EntityGuard.newFrame();
		GlyphGuard.newFrame();
		TextDisplayGuard.newFrame();
		BannerGuard.newPass();
		ConnectionGuard.onFrame((Minecraft) (Object) this);
	}

	@WrapOperation(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/PacketProcessor;processQueuedPackets()V"))
	private void crashcushion$packets(PacketProcessor packets, Operation<Void> original) {
		FreezeGuard.game(() -> original.call(packets));
	}

	@WrapOperation(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;runAllTasks()V"))
	private void crashcushion$tasks(Minecraft mc, Operation<Void> original) {
		FreezeGuard.game(() -> original.call(mc));
	}

	@WrapOperation(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;tick()V"))
	private void crashcushion$tick(Minecraft mc, Operation<Void> original) {
		if (!FreezeGuard.left()) FreezeGuard.game(() -> original.call(mc));
	}

	// After running out of memory the game stops handling packets and never starts again, so joining a
	// server gets stuck until you restart. Go back to normal once that screen is closed.
	@WrapOperation(method = "run", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;runTick(Z)V"))
	private void crashcushion$afterOutOfMemory(Minecraft mc, boolean advanceGameTime, Operation<Void> original, @Local(ordinal = 0) LocalBooleanRef outOfMemory) {
		if (Config.vanillaCrashFixes && outOfMemory.get() && !(mc.gui.screen() instanceof OutOfMemoryScreen)) {
			outOfMemory.set(false);
			advanceGameTime = true;
		}
		original.call(mc, advanceGameTime);
	}
}
