package com.crashcushion.mixin.render;

import com.crashcushion.guard.world.SectionSize;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

// see SectionSize
@Mixin(BufferBuilder.class)
public abstract class SectionBuilderMixin implements SectionSize.Builder {
	@Shadow private int vertices;
	@Shadow @Final private int vertexSize;
	@Shadow @Final private ByteBufferBuilder buffer;

	@Override
	public boolean crashcushion$full(int bytes) {
		return (this.vertices + 4L) * this.vertexSize > bytes;
	}

	@Override
	public void crashcushion$cut(boolean sorted) {
		long most = SectionSize.sides(this.vertexSize * 4, 0, sorted) * 4L;
		if (this.vertices <= most) return;
		((SectionSize.Buffer) this.buffer).crashcushion$cut(most * this.vertexSize, (long) this.vertices * this.vertexSize);
		this.vertices = (int) most;
	}
}
