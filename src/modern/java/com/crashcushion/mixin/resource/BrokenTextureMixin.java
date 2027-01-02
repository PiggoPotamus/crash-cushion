package com.crashcushion.mixin.resource;

import com.crashcushion.CrashCushion;
import com.crashcushion.config.Config;
import com.crashcushion.guard.resource.PackLimits;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.io.FileNotFoundException;
import net.minecraft.client.renderer.texture.CubemapTextureProvider;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// One picture that's broken or too big stops all packs from loading. Only make that one purple and black.
@Mixin(targets = "net.minecraft.client.renderer.texture.TextureManager$Entry")
public abstract class BrokenTextureMixin {
	@WrapOperation(
		method = "loadContents",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/texture/TextureProvider;prepareState(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/texture/TextureProvider$IntermediaryResources;"
		)
	)
	private TextureProvider.IntermediaryResources crashcushion$load(TextureProvider<?, ?> provider,
			ResourceManager packs, Identifier id, Operation<TextureProvider.IntermediaryResources> original) {
		if (!Config.packFixes) return original.call(provider, packs, id);
		try {
			var loaded = original.call(provider, packs, id);
			if (!(loaded instanceof TextureContents contents)
				|| PackLimits.usable(contents.image(), provider instanceof CubemapTextureProvider)) return loaded;
			contents.close();
			CrashCushion.LOGGER.warn("Texture {} has a size that can't be used", id);
		} catch (Exception e) {
			if (!(e instanceof FileNotFoundException)) CrashCushion.LOGGER.warn("Texture {} can't be read", id, e);
		}
		return provider.missingState();
	}
}
