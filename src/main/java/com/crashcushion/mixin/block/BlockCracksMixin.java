package com.crashcushion.mixin.block;

import com.crashcushion.config.Config;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A server can show cracks from anything, also from nobody, and each stays for 20 seconds. Those of players always show.
@Mixin(ClientLevel.class)
public abstract class BlockCracksMixin {
	@Shadow @Final private Int2ObjectMap<?> destroyingBlocks;

	@Inject(method = "destroyBlockProgress", at = @At("HEAD"), cancellable = true)
	private void crashcushion$limit(int id, BlockPos pos, int progress, CallbackInfo ci) {
		if (this.destroyingBlocks.size() < 1000 || !Config.vanillaCrashFixes || progress < 0 || progress > 9
			|| this.destroyingBlocks.containsKey(id)) return;
		if (!(Minecraft.getInstance().level.getEntity(id) instanceof Player)) ci.cancel();
	}
}
