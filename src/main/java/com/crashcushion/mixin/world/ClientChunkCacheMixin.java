package com.crashcushion.mixin.world;

import com.crashcushion.guard.block.BlockEntityGuard;
import com.crashcushion.guard.world.ChunkGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// MC-313730: the server picks the view distance and the client makes room for all of it at once, so
// a huge number runs the game out of memory. The rest of the game never uses more than 32.
@Mixin(ClientChunkCache.class)
public abstract class ClientChunkCacheMixin {
	@ModifyVariable(method = "calculateStorageRange", at = @At("HEAD"), argsOnly = true)
	private static int crashcushion$limitRange(int viewRange) {
		return ChunkGuard.limitViewDistance(viewRange);
	}

	// With a smaller view distance, the chunks outside of it are dropped without being unloaded.
	@ModifyExpressionValue(
		method = "updateViewRadius",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientChunkCache$Storage;inRange(II)Z")
	)
	private boolean crashcushion$countDropped(boolean kept, @Local LevelChunk chunk) {
		if (!kept) BlockEntityGuard.unload(chunk);
		return kept;
	}
}
