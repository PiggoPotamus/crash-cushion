package com.crashcushion.mixin.resource;

import com.crashcushion.guard.resource.PackLoad;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import net.minecraft.util.Unit;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ReloadableResourceManager.class)
public abstract class ReloadableResourceManagerMixin {
	@Shadow @Final private PackType type;

	@WrapMethod(method = "createReload")
	private ReloadInstance crashcushion$load(Executor background, Executor game, CompletableFuture<Unit> first,
			List<PackResources> packs, Operation<ReloadInstance> original) {
		if (type != PackType.CLIENT_RESOURCES) return original.call(background, game, first, packs);
		return PackLoad.start(packs, background, game, (inBackground, inGame) -> original.call(inBackground, inGame, first, packs));
	}
}
