package com.crashcushion.mixin.render;

import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// For each thing it draws, the game searches the list of all textures used so far. A text with thousands of
// different player heads takes most of a second a frame that way, so a long list gets a map.
@Mixin(targets = "net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer$Group")
public abstract class RenderTypeGroupMixin {
	@Unique private final Map<Object, Integer> crashcushion$places = new HashMap<>();
	@Unique private int crashcushion$known;

	@WrapOperation(method = "getOrAddDraw", at = @At(value = "INVOKE", target = "Ljava/util/List;indexOf(Ljava/lang/Object;)I"))
	private int crashcushion$find(List<?> types, Object type, Operation<Integer> original) {
		if (!Config.vanillaCrashFixes || types.size() < 64) return original.call(types, type);
		// it only ever grows
		while (this.crashcushion$known < types.size()) {
			this.crashcushion$places.putIfAbsent(types.get(this.crashcushion$known), this.crashcushion$known++);
		}
		return this.crashcushion$places.getOrDefault(type, -1);
	}
}
