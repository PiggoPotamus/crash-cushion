package com.crashcushion.mixin.screen;

import com.crashcushion.config.Config;
import com.crashcushion.guard.screen.AdvancementOrder;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementTree;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// Removing many advancements can write thousands of lines to the log.
@Mixin(AdvancementTree.class)
public abstract class AdvancementTreeMixin {
	@Shadow public abstract @Nullable AdvancementNode get(Identifier id);

	@ModifyVariable(method = "addAll", at = @At("HEAD"), argsOnly = true)
	private Iterable<AdvancementHolder> crashcushion$parentsFirst(Iterable<AdvancementHolder> advancements) {
		return AdvancementOrder.sorted(advancements, this::get);
	}

	@WrapWithCondition(
		method = "remove(Lnet/minecraft/advancements/AdvancementNode;)V",
		at = @At(value = "INVOKE", target = "Lorg/slf4j/Logger;info(Ljava/lang/String;Ljava/lang/Object;)V", remap = false)
	)
	private boolean crashcushion$quietRemove(Logger logger, String message, Object id) {
		return !Config.toastGuard;
	}

	@WrapWithCondition(
		method = "remove(Ljava/util/Set;)V",
		at = @At(value = "INVOKE", target = "Lorg/slf4j/Logger;warn(Ljava/lang/String;Ljava/lang/Object;)V", remap = false)
	)
	private boolean crashcushion$quietUnknown(Logger logger, String message, Object id) {
		return !Config.toastGuard;
	}
}
