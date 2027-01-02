package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.Broken;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

// remembers which entity it was, for when drawing it fails
@Mixin(EntityRenderState.class)
public abstract class RecoverDrawnEntityMixin implements Broken.Drawn {
	@Unique private int crashcushion$id = Integer.MIN_VALUE;

	@Override
	public void crashcushion$setEntity(int id) {
		crashcushion$id = id;
	}

	@Override
	public int crashcushion$entity() {
		return crashcushion$id;
	}
}
