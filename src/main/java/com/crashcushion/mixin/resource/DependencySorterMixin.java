package com.crashcushion.mixin.resource;

import com.crashcushion.guard.resource.PackLoopGuard;
import com.google.common.collect.Multimap;
import net.minecraft.util.DependencySorter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Sorts fonts and tags. see PackLoopGuard
@Mixin(DependencySorter.class)
public abstract class DependencySorterMixin {
	@Inject(method = "isCyclic", at = @At("HEAD"), cancellable = true)
	private static <K> void crashcushion$onlyOnce(Multimap<K, K> dependencies, K from, K to, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(PackLoopGuard.leadsTo(dependencies, from, to));
	}
}
