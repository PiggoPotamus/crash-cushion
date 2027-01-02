package com.crashcushion.mixin.world;

import com.crashcushion.config.Config;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.resources.MapTextureManager;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A server sends every framed map in the dimension. The picture takes most of the memory, so wait
// until a map is drawn for the first time. That makes the picture too.
@Mixin(MapTextureManager.class)
public abstract class MapTextureManagerMixin {
	@Shadow @Final private Int2ObjectMap<?> maps;

	@Inject(method = "update", at = @At("HEAD"), cancellable = true)
	private void crashcushion$notYet(MapId id, MapItemSavedData data, CallbackInfo ci) {
		if (Config.mapGuard && !maps.containsKey(id.id())) ci.cancel();
	}
}
