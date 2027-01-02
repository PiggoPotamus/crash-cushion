package com.crashcushion.mixin.resource;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.renderer.Sheets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Banner patterns can have any name too, see AtlasGlyphProviderMixin. The real ones are quickly made again.
@Mixin(Sheets.class)
public abstract class SheetsMixin {
	@WrapOperation(
		method = {"getBannerSprite", "getShieldSprite"},
		at = @At(
			value = "INVOKE",
			target = "Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"
		)
	)
	private static Object crashcushion$startOver(Map<Object, Object> sprites, Object pattern,
			Function<Object, Object> make, Operation<Object> original) {
		if (sprites.size() >= 4096) sprites.clear();
		return original.call(sprites, pattern, make);
	}
}
