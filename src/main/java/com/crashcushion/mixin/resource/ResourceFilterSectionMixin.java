package com.crashcushion.mixin.resource;

import com.crashcushion.guard.resource.FilterGuard;
import net.minecraft.server.packs.resources.ResourceFilterSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ResourceFilterSection.class)
public abstract class ResourceFilterSectionMixin {
	@Unique private final FilterGuard.Work crashcushion$work = FilterGuard.current();

	// Just going through a huge list for every file is slow too.
	@Inject(method = {"isNamespaceFiltered", "isPathFiltered"}, at = @At("HEAD"), cancellable = true)
	private void crashcushion$skipList(String text, CallbackInfoReturnable<Boolean> cir) {
		if (crashcushion$work.spent()) cir.setReturnValue(false);
	}
}
