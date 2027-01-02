package com.crashcushion.mixin.world;

import com.crashcushion.config.Config;
import com.crashcushion.guard.text.NameTagGuard;
import com.google.common.collect.Iterables;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.Optional;
import net.minecraft.client.renderer.MapRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Every icon on a map is drawn (with its name) for every copy of the map you can see, every frame.
@Mixin(MapRenderer.class)
public abstract class MapRendererMixin {
	@ModifyExpressionValue(
		method = "extractRenderState",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/saveddata/maps/MapItemSavedData;getDecorations()Ljava/lang/Iterable;"
		)
	)
	private Iterable<MapDecoration> crashcushion$cap(Iterable<MapDecoration> decorations) {
		return Config.mapGuard ? Iterables.limit(decorations, Config.mapMaxIcons) : decorations;
	}

	@ModifyExpressionValue(
		method = "extractDecorationRenderState",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/saveddata/maps/MapDecoration;name()Ljava/util/Optional;")
	)
	private Optional<Component> crashcushion$shortName(Optional<Component> name) {
		return Config.mapGuard ? name.map(NameTagGuard::mapName) : name;
	}
}
