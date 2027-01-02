package com.crashcushion.mixin.text;

import com.crashcushion.guard.resource.PackLoopGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Collection;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// A font takes over all the parts of the fonts it points at, so they can double with every step.
@Mixin(targets = "net.minecraft.client.gui.font.FontManager$UnresolvedBuilderBundle")
public abstract class FontPartsMixin {
	@WrapOperation(method = "resolve", at = @At(value = "INVOKE", target = "Ljava/util/List;addAll(Ljava/util/Collection;)Z"))
	private boolean crashcushion$limit(List<Object> parts, Collection<Object> added, Operation<Boolean> original) {
		int left = PackLoopGuard.MAX_FONT_PARTS - parts.size();
		if (added.size() <= left) return original.call(parts, added);
		return left > 0 && original.call(parts, added.stream().limit(left).toList());
	}
}
