package com.crashcushion.displaytext;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.ARGB;
import org.joml.Matrix4fc;
import org.lwjgl.system.MemoryUtil;

/** Records the vertices glyphs write, to write them again later with another pose, light and opacity. */
final class QuadList implements VertexConsumer {
	private static final int FLOATS = 5;

	final RenderType type;
	/** x, y, z, u, v for every vertex */
	private float[] floats = new float[4 * FLOATS]; // see-through text can need a list for every letter, so start small
	private int[] colors = new int[4];
	private int count;

	QuadList(RenderType type) {
		this.type = type;
	}

	void trim() {
		floats = Arrays.copyOf(floats, count * FLOATS);
		colors = Arrays.copyOf(colors, count);
	}

	void addTo(TextBounds bounds) {
		for (int f = 0; f < floats.length; f += FLOATS) {
			bounds.add(floats[f], floats[f + 1], floats[f + 2]);
		}
	}

	void write(VertexConsumer target, Matrix4fc pose, int light, int opacity) {
		if (target.getClass() == BufferBuilder.class && (Object) target instanceof DirectBuffer buffer) {
			VertexLayout layout = buffer.displaytext$layout();
			if (layout != null) {
				writeDirect(buffer.displaytext$reserve(count), layout, pose, light, opacity);
				return;
			}
		}
		for (int i = 0, f = 0; i < count; i++, f += FLOATS) {
			target.addVertex(pose, floats[f], floats[f + 1], floats[f + 2]).setColor(fade(colors[i], opacity))
				.setUv(floats[f + 3], floats[f + 4]).setLight(light);
		}
	}

	private void writeDirect(long pointer, VertexLayout layout, Matrix4fc pose, int light, int opacity) {
		float[] floats = this.floats;
		int[] colors = this.colors;
		int uv = layout.uv(), color = layout.color(), lightOffset = layout.light(), size = layout.size();
		float m00 = pose.m00(), m01 = pose.m01(), m02 = pose.m02();
		float m10 = pose.m10(), m11 = pose.m11(), m12 = pose.m12();
		float m20 = pose.m20(), m21 = pose.m21(), m22 = pose.m22();
		float m30 = pose.m30(), m31 = pose.m31(), m32 = pose.m32();
		int lastColor = 0, packedColor = 0;

		for (int i = 0, f = 0; i < colors.length; i++, f += FLOATS, pointer += size) {
			float x = floats[f], y = floats[f + 1], z = floats[f + 2];
			// added up in the same order as Matrix4f.transformPosition, so it rounds the same way as vanilla
			MemoryUtil.memPutFloat(pointer, m00 * x + (m10 * y + (m20 * z + m30)));
			MemoryUtil.memPutFloat(pointer + 4, m01 * x + (m11 * y + (m21 * z + m31)));
			MemoryUtil.memPutFloat(pointer + 8, m02 * x + (m12 * y + (m22 * z + m32)));
			MemoryUtil.memPutFloat(pointer + uv, floats[f + 3]);
			MemoryUtil.memPutFloat(pointer + uv + 4, floats[f + 4]);
			if (colors[i] != lastColor) {
				lastColor = colors[i];
				packedColor = ARGB.toABGR(fade(lastColor, opacity));
			}
			MemoryUtil.memPutInt(pointer + color, packedColor);
			if (lightOffset >= 0) {
				MemoryUtil.memPutInt(pointer + lightOffset, light);
			}
		}
	}

	/** Colours are recorded at full opacity. Only a style's own shadow colour can be faded already. */
	private static int fade(int color, int opacity) {
		if (opacity == 255) {
			return color;
		}
		int alpha = ARGB.alpha(color);
		return ARGB.color(alpha == 255 ? opacity : ARGB.as8BitChannel(opacity / 255F * (alpha / 255F)), color);
	}

	@Override
	public VertexConsumer addVertex(float x, float y, float z) {
		if (count == colors.length) {
			floats = Arrays.copyOf(floats, floats.length * 2);
			colors = Arrays.copyOf(colors, count * 2);
		}
		int f = count++ * FLOATS;
		floats[f] = x;
		floats[f + 1] = y;
		floats[f + 2] = z;
		return this;
	}

	@Override
	public VertexConsumer setColor(int color) {
		colors[count - 1] = color;
		return this;
	}

	@Override
	public VertexConsumer setColor(int r, int g, int b, int a) {
		return setColor(ARGB.color(a, r, g, b));
	}

	@Override
	public VertexConsumer setUv(float u, float v) {
		int f = (count - 1) * FLOATS;
		floats[f + 3] = u;
		floats[f + 4] = v;
		return this;
	}

	// text has nothing else, and light is added when drawing
	@Override public VertexConsumer setUv1(int u, int v) { return this; }
	@Override public VertexConsumer setUv2(int u, int v) { return this; }
	@Override public VertexConsumer setUv3(float u, float v) { return this; }
	@Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
	@Override public VertexConsumer setLineWidth(float width) { return this; }
}
