package com.crashcushion.mixin.block;

import com.crashcushion.config.Config;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.TransientBlockRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A falling block that landed is drawn on its own until its chunk is rebuilt, also behind you and far away.
// The others only show up a moment later, like before 26.3.
@Mixin(LevelRenderer.class)
public abstract class TransientBlocksMixin {
	@Shadow @Final private Long2ObjectLinkedOpenHashMap<TransientBlockRenderState> transientBlocks;

	@Inject(method = "addTransientBlock", at = @At("HEAD"), cancellable = true)
	private void crashcushion$limit(long pos, TransientBlockRenderState block, CallbackInfo ci) {
		if (Config.entityGuard && transientBlocks.size() >= 2048 && !transientBlocks.containsKey(pos)) ci.cancel();
	}
}
