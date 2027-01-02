package com.crashcushion.displaytext;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormatElement;
import java.nio.ByteOrder;
import org.jspecify.annotations.Nullable;

/** Where the parts of a text vertex are. The position is always first. light is -1 if there is none (see-through text). */
public record VertexLayout(int size, int uv, int color, int light) {
	private static final @Nullable VertexLayout NORMAL = read(DefaultVertexFormat.POSITION_TEX_LIGHTMAP_COLOR);
	private static final @Nullable VertexLayout SEE_THROUGH = read(DefaultVertexFormat.POSITION_TEX_COLOR);

	/** null if it isn't one of the two vanilla text formats, or another mod changed them */
	public static @Nullable VertexLayout of(VertexFormat format) {
		if (format == DefaultVertexFormat.POSITION_TEX_LIGHTMAP_COLOR) {
			return NORMAL;
		}
		return format == DefaultVertexFormat.POSITION_TEX_COLOR ? SEE_THROUGH : null;
	}

	private static @Nullable VertexLayout read(VertexFormat format) {
		int uv = offset(format, "UV0", GpuFormat.RG32_FLOAT);
		int color = offset(format, "Color", GpuFormat.RGBA8_UNORM);
		int light = offset(format, "UV2", GpuFormat.RG16_SINT);
		int parts = light < 0 ? 3 : 4;
		// the size check makes sure that nothing else is in there
		boolean known = offset(format, "Position", GpuFormat.RGB32_FLOAT) == 0 && uv >= 0 && color >= 0
				&& format.getElements().size() == parts && format.getVertexSize() == (light < 0 ? 24 : 28);
		return known && ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN
			? new VertexLayout(format.getVertexSize(), uv, color, light) : null;
	}

	private static int offset(VertexFormat format, String name, GpuFormat type) {
		VertexFormatElement element = format.getElement(name);
		return element != null && element.format() == type ? element.offset() : -1;
	}
}
