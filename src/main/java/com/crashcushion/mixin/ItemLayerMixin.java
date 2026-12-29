package com.crashcushion.mixin;

import com.crashcushion.guard.ItemGuard;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

// see ItemGuard
@Mixin(ItemStackRenderState.LayerRenderState.class)
public abstract class ItemLayerMixin implements ItemGuard.Sides {
	@Shadow private net.minecraft.client.resources.model.geometry.ItemQuads quads;
	@Shadow private @Nullable SpecialModelRenderer<Object> specialRenderer;

	@Override
	public int crashcushion$sides() {
		return specialRenderer == null ? quads.all().size() : 64; // heads, chests and the like take about as long
	}
}
