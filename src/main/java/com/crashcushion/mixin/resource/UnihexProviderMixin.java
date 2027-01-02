package com.crashcushion.mixin.resource;

import com.crashcushion.guard.resource.PackLimits;
import java.io.InputStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// These fonts are a zip inside the pack, so the limit for files only sees its packed size.
@Mixin(targets = "net.minecraft.client.gui.font.providers.UnihexProvider$Definition")
public abstract class UnihexProviderMixin {
	@ModifyArg(
		method = "loadData",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/font/providers/UnihexProvider;readFromStream(Ljava/io/InputStream;Lnet/minecraft/client/gui/font/providers/UnihexProvider$ReaderOutput;)V")
	)
	private InputStream crashcushion$limit(InputStream stream) {
		return PackLimits.text(PackLimits.file(true, stream));
	}
}
