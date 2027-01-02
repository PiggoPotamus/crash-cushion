package com.crashcushion.mixin.text;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.Map;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.AtlasGlyphProvider;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// Pictures in text can have any name, and the game remembered all of the made-up ones.
@Mixin(AtlasGlyphProvider.class)
public abstract class AtlasGlyphProviderMixin {
	@Shadow @Final private GlyphSource missingWrapper;
	@Shadow @Final private Map<Identifier, GlyphSource> wrapperCache;

	@ModifyReturnValue(method = "sourceForSprite", at = @At("RETURN"))
	private GlyphSource crashcushion$forget(GlyphSource source, Identifier id) {
		if (source == missingWrapper) wrapperCache.remove(id);
		return source;
	}
}
