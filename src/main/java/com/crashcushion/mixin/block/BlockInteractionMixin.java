package com.crashcushion.mixin.block;

import com.crashcushion.guard.block.BlockEntityGuard;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class BlockInteractionMixin {
	@Inject(method = "useItemOn", at = @At("HEAD"))
	private void crashcushion$prioritize(LocalPlayer player, InteractionHand hand, BlockHitResult hit,
			CallbackInfoReturnable<InteractionResult> cir) {
		BlockEntityGuard.interact((ClientLevel) player.level(), hit.getBlockPos(), player.getEyePosition());
	}
}
