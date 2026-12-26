package com.crashcushion.displaytext.mixin;

import net.minecraft.client.renderer.entity.state.TextDisplayEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import com.crashcushion.displaytext.TextCache;

@Mixin(TextDisplayEntityRenderState.class)
public class TextDisplayStateMixin implements TextCache.Holder {
	@Unique private TextCache displaytext$cache = new TextCache();

	@Override
	public TextCache displaytext$cache() {
		return displaytext$cache;
	}

	@Override
	public void displaytext$cache(TextCache cache) {
		displaytext$cache = cache;
	}
}
