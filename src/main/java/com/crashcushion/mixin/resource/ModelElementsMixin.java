package com.crashcushion.mixin.resource;

import com.crashcushion.config.Config;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.resources.model.cuboid.UnbakedCuboidGeometry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// One block or item with hundreds of thousands of parts. Very detailed ones have a few thousand.
@Mixin(UnbakedCuboidGeometry.class)
public abstract class ModelElementsMixin {
	@Unique private static final int MAX_ELEMENTS = 16_384;

	@ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
	private static List<?> crashcushion$limit(List<?> elements) {
		return Config.packFixes && elements.size() > MAX_ELEMENTS ? new ArrayList<>(elements.subList(0, MAX_ELEMENTS)) : elements;
	}
}
