package com.crashcushion.mixin.render;

import com.crashcushion.config.Config;
import com.crashcushion.guard.world.SectionSize;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// See SectionSize. What equal sides have in common is only written once, after all of them.
@Mixin(SectionBufferBuilder.class)
public abstract class SectionBuilderMixin implements SectionSize.Builder {
	@Shadow private int vertices;
	@Shadow @Final private ByteBufferBuilder buffer;
	@Shadow @Final private ChunkSectionLayer layer;

	@Override
	public boolean crashcushion$full(int bytes) {
		return (this.vertices / 4 + 1L) * this.layer.vertexBufferFaceSize() > bytes;
	}

	// Not at the start, other mods still add something there.
	@Inject(
		method = "storeMesh",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/blaze3d/vertex/ByteBufferBuilder;build()Lcom/mojang/blaze3d/vertex/ByteBufferBuilder$Result;"
		),
		cancellable = true
	)
	private void crashcushion$cut(CallbackInfoReturnable<MeshData> cir) {
		if (!Config.packFixes) return;
		var written = (SectionSize.Buffer) this.buffer;
		int side = this.layer.vertexBufferFaceSize();
		int sides = this.vertices / 4;
		int fit = SectionSize.sides(side, written.crashcushion$size() - (long) sides * side, this.layer == ChunkSectionLayer.TRANSLUCENT);
		if (sides <= fit) return;
		this.vertices = fit * 4;
		// nothing may stay in the buffer, the next section uses it too
		written.crashcushion$cut((long) fit * side, fit == 0 ? written.crashcushion$size() : (long) sides * side);
		if (fit == 0) cir.setReturnValue(null);
	}
}
