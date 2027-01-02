package com.crashcushion.mixin.resource;

import com.crashcushion.CrashCushion;
import com.crashcushion.guard.resource.FilterGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceFilterSection;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPackResourceManager.class)
public abstract class MultiPackResourceManagerMixin {
	@Unique private boolean crashcushion$resources;

	@Inject(method = "<init>", at = @At(value = "INVOKE", target = "Ljava/util/List;copyOf(Ljava/util/Collection;)Ljava/util/List;"))
	private void crashcushion$reload(PackType type, List<PackResources> packs, CallbackInfo ci) {
		// Servers have one for data packs, and joining makes one too.
		crashcushion$resources = type == PackType.CLIENT_RESOURCES;
		if (crashcushion$resources) FilterGuard.reload();
	}

	// A pattern with thousands of brackets runs out of stack. Vanilla only expects normal errors, and closes.
	@WrapMethod(method = "getPackFilterSection")
	private @Nullable ResourceFilterSection crashcushion$brackets(PackResources pack, Operation<ResourceFilterSection> original) {
		try {
			return FilterGuard.readPack(crashcushion$resources, () -> original.call(pack));
		} catch (StackOverflowError e) {
			CrashCushion.LOGGER.warn("Ignoring the filter of pack {}, it's nested too deep", pack.packId());
			return null;
		}
	}
}
