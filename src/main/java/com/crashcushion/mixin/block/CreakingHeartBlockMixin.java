package com.crashcushion.mixin.block;

import com.crashcushion.CrashCushion;
import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CreakingHeartBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// MC-313342: data packs can tag a block as a log even if it has no axis.
@Mixin(CreakingHeartBlock.class)
public abstract class CreakingHeartBlockMixin {
	@WrapOperation(
		method = "hasRequiredLogs",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/tags/TagKey;)Z")
	)
	private static boolean crashcushion$validLog(BlockState state, TagKey<Block> tag, Operation<Boolean> original) {
		return original.call(state, tag)
			&& (!Config.vanillaCrashFixes || !CrashCushion.onClientThread() || state.hasProperty(CreakingHeartBlock.AXIS));
	}
}
