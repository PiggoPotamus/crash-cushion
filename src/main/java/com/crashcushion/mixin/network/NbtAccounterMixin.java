package com.crashcushion.mixin.network;

import com.crashcushion.config.Config;
import com.crashcushion.guard.network.ConnectionGuard;
import com.crashcushion.guard.network.KickGuard;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.nbt.NbtAccounter;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// "Chunk ban": a block or item with over 2 MB of data (a banner with 16384 layers) kicks you every
// time it's sent. The same data in a block entity packet has no limit, so allow more here.
// Only from another server. Your own world reads what your friends send with this too.
@Mixin(NbtAccounter.class)
public abstract class NbtAccounterMixin {
	// An item can be 512 deep by itself, and in a text or a campfire it's a few deeper. That kicks everyone who gets it.
	@Unique private static final int DEPTH = 1024;

	@Shadow @Final private long quota;
	@Shadow @Final private int maxDepth;

	@ModifyReturnValue(method = {"defaultQuota", "unlimitedHeap"}, at = @At("RETURN"))
	private static NbtAccounter crashcushion$biggerTags(NbtAccounter original) {
		if (!Config.chunkBanFix || !ConnectionGuard.remote() || KickGuard.readsLikeServer()) return original;
		var limits = (NbtAccounterMixin) (Object) original;
		// another mod can have its own size
		long size = limits.quota == NbtAccounter.DEFAULT_NBT_QUOTA ? NbtAccounter.UNCOMPRESSED_NBT_QUOTA : limits.quota;
		return new NbtAccounter(size, Math.max(limits.maxDepth, DEPTH));
	}
}
