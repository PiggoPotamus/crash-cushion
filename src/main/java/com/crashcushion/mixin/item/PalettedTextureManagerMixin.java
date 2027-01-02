package com.crashcushion.mixin.item;

import com.crashcushion.config.Config;
import com.crashcushion.guard.item.TrimTextures;
import java.util.Map;
import net.minecraft.client.resources.palette.PalettedTextureManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Every armor trim gets its own copy of the texture, also with a made-up palette, and it's kept until
// the next resource reload. Each new one searches all the earlier ones, so it gets slower and slower.
@Mixin(PalettedTextureManager.class)
public abstract class PalettedTextureManagerMixin {
	@Shadow @Final private Map<?, ?> handles;
	@Unique private long crashcushion$pixels;

	@Inject(
		method = "getOrPrepare",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/resources/palette/PalettedTextureManager;prepareSlot(Lnet/minecraft/resources/Identifier;Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/resources/palette/PalettedTextureManager$Handle;"
		),
		cancellable = true
	)
	private void crashcushion$limit(Identifier texture, Identifier palette, CallbackInfoReturnable<PalettedTextureManager.Handle> cir) {
		if (!Config.itemFixes) return;
		if (this.handles.size() >= TrimTextures.MAX || this.crashcushion$pixels >= TrimTextures.MAX_PIXELS) {
			cir.setReturnValue(TrimTextures.SKIPPED);
		}
	}

	@Inject(method = "allocateSlot", at = @At("RETURN"))
	private void crashcushion$count(int width, int height, CallbackInfoReturnable<?> cir) {
		this.crashcushion$pixels += (long) width * height;
	}

	// also when the packs are loaded again
	@Inject(method = "close", at = @At("RETURN"))
	private void crashcushion$forget(CallbackInfo ci) {
		this.crashcushion$pixels = 0;
	}
}
