package com.crashcushion.mixin.resource;

import com.crashcushion.config.Config;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.resources.model.ModelDiscovery;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// A model that's based on a model that's based on a model, thousands of times. The game goes through all of them
// again and again. Normal ones have about 5.
@Mixin(ModelDiscovery.class)
public abstract class ModelDiscoveryMixin {
	@ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
	private static Map<Identifier, UnbakedModel> crashcushion$limitParents(Map<Identifier, UnbakedModel> models) {
		if (!Config.packFixes || models.values().stream().noneMatch(model -> crashcushion$tooDeep(models, model))) return models;
		Map<Identifier, UnbakedModel> kept = new HashMap<>(models);
		kept.values().removeIf(model -> crashcushion$tooDeep(models, model));
		return kept;
	}

	@Unique
	private static boolean crashcushion$tooDeep(Map<Identifier, UnbakedModel> models, UnbakedModel model) {
		for (int i = 0; i < 100; i++) {
			if (model == null || model.parent() == null) return false;
			model = models.get(model.parent());
		}
		return true;
	}
}
