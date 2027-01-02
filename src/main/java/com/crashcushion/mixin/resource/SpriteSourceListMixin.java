package com.crashcushion.mixin.resource;

import com.crashcushion.guard.resource.PackLimits;
import java.util.Collection;
import java.util.List;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(SpriteSourceList.class)
public abstract class SpriteSourceListMixin {
	@ModifyArg(method = "load", at = @At(value = "INVOKE", target = "Ljava/util/List;addAll(Ljava/util/Collection;)Z"))
	private static Collection<SpriteSource> crashcushion$folders(Collection<SpriteSource> sources) {
		return PackLimits.folders(List.copyOf(sources));
	}
}
