package com.crashcushion.displaytext.mixin;

import com.crashcushion.displaytext.FullBlock;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.font.GlyphBitmap;
import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.UnbakedGlyph;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.providers.BitmapProvider;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.client.gui.font.providers.BitmapProvider$Glyph")
public class BitmapGlyphMixin {
	@Shadow @Final private BitmapProvider.ImageDataHolder imageData;
	@Shadow @Final private int offsetX;
	@Shadow @Final private int offsetY;
	@Shadow @Final private int width;
	@Shadow @Final private int height;

	@WrapOperation(
		method = "bake",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/blaze3d/font/UnbakedGlyph$Stitcher;stitch(Lcom/mojang/blaze3d/font/GlyphInfo;Lcom/mojang/blaze3d/font/GlyphBitmap;)Lnet/minecraft/client/gui/font/glyphs/BakedGlyph;"
		)
	)
	private BakedGlyph displaytext$findSolid(UnbakedGlyph.Stitcher stitcher, GlyphInfo info, GlyphBitmap bitmap,
			Operation<BakedGlyph> original) {
		BakedGlyph baked = original.call(stitcher, info, bitmap);
		// glyphs that don't fit come back as the shared missing glyph, which has another info
		if (baked instanceof FullBlock.Baked block && baked.info() == info && displaytext$isSolidWhite()) {
			block.displaytext$markSolid();
		}
		return baked;
	}

	@Unique
	private boolean displaytext$isSolidWhite() {
		NativeImage image = imageData.image;
		if (image.format() != NativeImage.Format.RGBA) {
			return false;
		}
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				if (image.getPixel(offsetX + x, offsetY + y) != -1) {
					return false;
				}
			}
		}
		return true;
	}
}
