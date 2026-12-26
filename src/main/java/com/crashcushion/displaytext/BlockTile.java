package com.crashcushion.displaytext;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** A repeating texture of one full block and the gap to its right and below it. */
final class BlockTile {
	private static final int WIDTH = (int) FullBlock.ADVANCE, HEIGHT = DisplayText.LINE_HEIGHT, SIZE = (int) FullBlock.SIZE;
	/** same inset as vanilla glyphs, keeps rounding at the edges from reaching the next texel */
	private static final float INSET = 0.01F;
	private static @Nullable GlyphRenderTypes renderTypes;

	private BlockTile() {}

	static RenderType renderType(Font.DisplayMode mode) {
		if (renderTypes == null) {
			Identifier id = Identifier.fromNamespaceAndPath("crashcushion", "block_tile");
			NativeImage image = new NativeImage(WIDTH, HEIGHT, true);
			for (int y = 0; y < SIZE; y++) {
				for (int x = 0; x < SIZE; x++) {
					image.setPixel(x, y, -1);
				}
			}
			Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
			renderTypes = GlyphRenderTypes.createForColorTexture(id);
		}
		return renderTypes.select(mode);
	}

	/** the last column and row end at the block, without its gap */
	static void add(QuadList target, float x, float y, int columns, int rows, int color) {
		float width = columns * WIDTH - (WIDTH - SIZE), height = rows * HEIGHT - (HEIGHT - SIZE);
		float u0 = INSET / WIDTH, u1 = (width - INSET) / WIDTH;
		float v0 = INSET / HEIGHT, v1 = (height - INSET) / HEIGHT;
		target.addVertex(x, y, 0).setUv(u0, v0).setColor(color);
		target.addVertex(x, y + height, 0).setUv(u0, v1).setColor(color);
		target.addVertex(x + width, y + height, 0).setUv(u1, v1).setColor(color);
		target.addVertex(x + width, y, 0).setUv(u1, v0).setColor(color);
	}
}
