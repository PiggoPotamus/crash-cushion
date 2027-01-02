package com.crashcushion.displaytext.mixin;

import com.crashcushion.displaytext.DirectBuffer;
import com.crashcushion.displaytext.VertexLayout;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(BufferBuilder.class)
public abstract class BufferBuilderMixin implements DirectBuffer {
	@Shadow @Final private static int MAX_VERTEX_COUNT;
	@Shadow @Final private ByteBufferBuilder buffer;
	@Shadow @Final private VertexFormat format;
	@Shadow @Final private PrimitiveTopology primitiveTopology;
	@Shadow @Final private int vertexSize;
	@Shadow private long vertexPointer;
	@Shadow private int vertices;

	@Shadow protected abstract void ensureBuilding();
	@Shadow protected abstract void endLastVertex();

	@Override
	public @Nullable VertexLayout displaytext$layout() {
		VertexLayout layout = primitiveTopology == PrimitiveTopology.QUADS ? VertexLayout.of(format) : null;
		return layout != null && layout.size() == vertexSize ? layout : null;
	}

	@Override
	public long displaytext$reserve(int count) {
		ensureBuilding();
		endLastVertex();
		if (vertices + count > MAX_VERTEX_COUNT) {
			throw new IllegalStateException("Too many vertices in one text buffer");
		}
		long pointer = buffer.reserve(count * vertexSize);
		vertices += count;
		// as if the last one had just been finished
		vertexPointer = pointer + (count - 1L) * vertexSize;
		return pointer;
	}
}
