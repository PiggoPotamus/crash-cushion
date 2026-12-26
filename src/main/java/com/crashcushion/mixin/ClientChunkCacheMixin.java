package com.crashcushion.mixin;

import com.crashcushion.guard.PacketGuard;
import net.minecraft.client.multiplayer.ClientChunkCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// MC-313730: the server picks the view distance and the client makes room for all of it at once, so
// a huge number runs the game out of memory. The rest of the game never uses more than 32.
@Mixin(ClientChunkCache.class)
public abstract class ClientChunkCacheMixin {
	@ModifyVariable(method = "calculateStorageRange", at = @At("HEAD"), argsOnly = true)
	private static int crashcushion$limitRange(int viewRange) {
		return PacketGuard.limitViewDistance(viewRange);
	}
}
