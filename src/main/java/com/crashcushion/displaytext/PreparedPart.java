package com.crashcushion.displaytext;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4fc;

/**
 * Prepared quads that vanilla draws as if they were one glyph. Getting the buffer some other way loses text next to
 * mods that make the glyph renderer remember its last buffer, like ImmediatelyFast.
 */
record PreparedPart(QuadList quads, int opacity) implements TextRenderable {
	@Override
	public void render(Matrix4fc pose, VertexConsumer buffer, int light, boolean flat) {
		quads.write(buffer, pose, light, opacity);
	}

	@Override
	public RenderType renderType(Font.DisplayMode mode) {
		return quads.type;
	}

	// only used for text on screens
	@Override public GpuTextureView textureView() { throw new UnsupportedOperationException(); }
	@Override public RenderPipeline guiPipeline() { throw new UnsupportedOperationException(); }
	@Override public float left() { return 0; }
	@Override public float top() { return 0; }
	@Override public float right() { return 0; }
	@Override public float bottom() { return 0; }
}
