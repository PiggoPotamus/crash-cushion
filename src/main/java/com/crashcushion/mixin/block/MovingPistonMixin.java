package com.crashcushion.mixin.block;

import com.crashcushion.CrashCushion;
import com.crashcushion.config.Config;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A moving piston has the shape of the block it moves. If that's a moving piston too, the game asks the
// same block again until it runs out of stack. No command can do it, /setblock makes one without any data. A plugin
// can with packets: a piston that pulls back, then block entity data for the moving piston the client made for it.
@Mixin(PistonMovingBlockEntity.class)
public abstract class MovingPistonMixin {
	@Shadow private BlockState movedState;

	@Inject(method = "loadAdditional", at = @At("TAIL"))
	private void crashcushion$notItself(ValueInput input, CallbackInfo ci) {
		if (Config.vanillaCrashFixes && CrashCushion.onClientThread() && movedState.is(Blocks.MOVING_PISTON)) {
			movedState = Blocks.AIR.defaultBlockState();
		}
	}
}
