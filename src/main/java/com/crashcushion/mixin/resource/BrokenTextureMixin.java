package com.crashcushion.mixin.resource;

import com.crashcushion.CrashCushion;
import com.crashcushion.config.Config;
import com.crashcushion.guard.resource.PackLimits;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.io.FileNotFoundException;
import net.minecraft.client.renderer.texture.CubeMapTexture;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.ReloadableTexture;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// One picture that's broken or too big stops all packs from loading. Only make that one purple and black.
@Mixin(TextureManager.class)
public abstract class BrokenTextureMixin {
	@WrapOperation(
		method = "loadContents",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/texture/ReloadableTexture;loadContents(Lnet/minecraft/server/packs/resources/ResourceManager;)Lnet/minecraft/client/renderer/texture/TextureContents;"
		)
	)
	private static TextureContents crashcushion$load(ReloadableTexture texture, ResourceManager packs,
			Operation<TextureContents> original) {
		if (!Config.packFixes) return original.call(texture, packs);
		boolean cube = texture instanceof CubeMapTexture; // the background of the title screen, six pictures in one
		try {
			TextureContents contents = original.call(texture, packs);
			if (PackLimits.usable(contents.image(), cube)) return contents;
			contents.close();
			CrashCushion.LOGGER.warn("Texture {} has a size that can't be used", texture.resourceId());
		} catch (Exception e) {
			if (!(e instanceof FileNotFoundException)) CrashCushion.LOGGER.warn("Texture {} can't be read", texture.resourceId(), e);
		}
		return cube ? new TextureContents(MissingTextureAtlasSprite.generateMissingImage(16, 96), null) : TextureContents.createMissing();
	}
}
