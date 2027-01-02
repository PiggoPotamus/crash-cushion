package com.crashcushion.mixin.item;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// An item can have thousands of made-up block properties, and mobs that wear it go through them every frame.
@Mixin(BlockItemStateProperties.class)
public abstract class BlockItemStatePropertiesMixin {
	@Shadow @Final private Map<String, String> properties;

	@ModifyExpressionValue(method = "apply", at = @At(value = "INVOKE", target = "Ljava/util/Map;entrySet()Ljava/util/Set;"))
	private Set<Map.Entry<String, String>> crashcushion$onlyReal(Set<Map.Entry<String, String>> all, BlockState state) {
		if (all.size() <= 16) return all;
		Map<String, String> real = new HashMap<>();
		for (Property<?> property : state.getProperties()) {
			String value = properties.get(property.getName());
			if (value != null) real.put(property.getName(), value);
		}
		return real.entrySet();
	}
}
