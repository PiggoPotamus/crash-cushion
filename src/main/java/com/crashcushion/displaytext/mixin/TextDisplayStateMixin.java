package com.crashcushion.displaytext.mixin;

import com.crashcushion.displaytext.TextCache;
import net.minecraft.client.renderer.entity.state.TextDisplayEntityRenderState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(TextDisplayEntityRenderState.class)
public class TextDisplayStateMixin implements TextCache.Holder {
	@Unique private @Nullable TextCache displaytext$cache;

	@Override
	public @Nullable TextCache displaytext$cache() {
		return displaytext$cache;
	}

	@Override
	public void displaytext$cache(TextCache cache) {
		displaytext$cache = cache;
	}
}
