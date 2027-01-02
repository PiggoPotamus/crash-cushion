package com.crashcushion.mixin.world;

import com.crashcushion.guard.world.ChunkGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.IdMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.BitStorage;
import net.minecraft.world.level.chunk.Palette;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A chunk lists its blocks once and then refers to them by number. Vanilla only notices a number
// that isn't in the list when it draws or walks into that block, and crashes. Only chunks from a
// server are read here.
@Mixin(PalettedContainer.class)
public abstract class PalettedContainerMixin {
	@WrapOperation(
		method = "read",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/chunk/Palette;read(Lnet/minecraft/network/FriendlyByteBuf;Lnet/minecraft/core/IdMap;)V"
		)
	)
	private void crashcushion$palette(Palette<?> palette, FriendlyByteBuf buffer, IdMap<?> ids,
			Operation<Void> original, @Share("palette") LocalRef<Palette<?>> kept) {
		kept.set(palette);
		original.call(palette, buffer, ids);
	}

	@WrapOperation(method = "read", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/BitStorage;getRaw()[J"))
	private long[] crashcushion$storage(BitStorage storage, Operation<long[]> original, @Share("storage") LocalRef<BitStorage> kept) {
		kept.set(storage);
		return original.call(storage);
	}

	@Inject(method = "read", at = @At("RETURN"))
	private void crashcushion$fixNumbers(CallbackInfo ci, @Share("palette") LocalRef<Palette<?>> palette,
			@Share("storage") LocalRef<BitStorage> storage) {
		if (palette.get() == null || storage.get() == null) return; // another mod reads it in its own way
		ChunkGuard.fixChunkNumbers(storage.get(), palette.get().getSize());
	}
}
