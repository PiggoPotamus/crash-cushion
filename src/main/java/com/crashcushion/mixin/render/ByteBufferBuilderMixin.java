package com.crashcushion.mixin.render;

import com.crashcushion.guard.world.SectionSize;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import org.lwjgl.system.libc.LibCString;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

// Growing by 2 MB at a time copies a big buffer over and over.
@Mixin(ByteBufferBuilder.class)
public abstract class ByteBufferBuilderMixin implements SectionSize.Buffer {
	@Shadow private long pointer;
	@Shadow private long writeOffset;
	@Shadow private long nextResultOffset;

	@Override
	public long crashcushion$size() {
		return this.writeOffset - this.nextResultOffset;
	}

	@Override
	public void crashcushion$cut(long start, long end) {
		long at = this.pointer + this.nextResultOffset;
		LibCString.nmemmove(at + start, at + end, crashcushion$size() - end);
		this.writeOffset -= end - start;
	}

	@ModifyConstant(method = "ensureCapacity", constant = @Constant(longValue = 2097152), require = 0)
	private long crashcushion$growFaster(long most) {
		return most * 16;
	}
}
