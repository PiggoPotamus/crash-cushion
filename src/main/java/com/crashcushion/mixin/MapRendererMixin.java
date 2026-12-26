package com.crashcushion.mixin;

import com.google.common.collect.Iterables;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.crashcushion.Config;
import net.minecraft.client.renderer.MapRenderer;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Every icon on a map is drawn (with its name) for every copy of the map you can see, every frame.
@Mixin(MapRenderer.class)
public abstract class MapRendererMixin {
	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/saveddata/maps/MapItemSavedData;getDecorations()Ljava/lang/Iterable;"))
	private Iterable<MapDecoration> crashcushion$cap(Iterable<MapDecoration> decorations) {
		return Config.mapGuard ? Iterables.limit(decorations, Config.mapMaxIcons) : decorations;
	}
}
