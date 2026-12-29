package com.crashcushion.mixin;

import com.crashcushion.guard.PackLoad;
import com.crashcushion.guard.ConnectionGuard;
import com.crashcushion.Config;
import com.crashcushion.CrashCushion;
import com.crashcushion.guard.DrawPass;
import com.crashcushion.guard.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.OutOfMemoryScreen;
import net.minecraft.network.PacketProcessor;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.concurrent.CompletableFuture;
import org.objectweb.asm.Opcodes;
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

	// Leaving can take long, like saving a big world, and stopping halfway would close the game.
	@Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At("HEAD"))
	private void crashcushion$leaving(CallbackInfo ci) {
		ConnectionGuard.pauseMonitoring();
		Minecraft mc = (Minecraft) (Object) this;
		if (mc.getConnection() != null) ConnectionGuard.onDisconnected(mc.isLocalServer());
	}

	// clearClientLevel is the switch back to configuration on the same connection.
	@Inject(method = {"disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", "clearClientLevel"},
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;level:Lnet/minecraft/client/multiplayer/ClientLevel;",
			opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
	private void crashcushion$detached(CallbackInfo ci) {
		CrashCushion.leftWorld();
	}

	@Inject(method = "clearResourcePacksOnError", at = @At("HEAD"), cancellable = true)
	private void crashcushion$keepOwnPacks(CallbackInfo ci, @Local(argsOnly = true) Throwable error) {
		if (PackLoad.dropServerPacks((Minecraft) (Object) this, error)) ci.cancel();
	}

	// runTick also handles packets and jobs like building the search index.
	@WrapMethod(method = "renderFrame")
	private void crashcushion$drawFrame(boolean advance, Operation<Void> original) {
		boolean before = DrawPass.drawing();
		DrawPass.setDrawing(true);
		try {
			original.call(advance);
		} finally {
			DrawPass.setDrawing(before);
		}
	}

	@Inject(method = "runTick", at = @At("HEAD"))
	private void crashcushion$frame(boolean advanceGameTime, CallbackInfo ci) {
		DrawPass.newFrame();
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
		if (FreezeGuard.left() || FreezeGuard.game(() -> original.call(mc))) return;
		// It may have stopped after sending where you are. Without this one before the next, the server disconnects you.
		if (mc.getConnection() != null && !mc.isPaused()) mc.getConnection().send(ServerboundClientTickEndPacket.INSTANCE);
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
