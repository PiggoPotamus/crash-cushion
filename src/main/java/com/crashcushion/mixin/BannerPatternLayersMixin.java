package com.crashcushion.mixin;

import com.crashcushion.CrashCushion;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.crashcushion.Config;
import com.crashcushion.guard.BannerGuard;
import java.util.List;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(BannerPatternLayers.class)
public abstract class BannerPatternLayersMixin implements BannerGuard.Trimmed {
	// Inventory keys hash the original component independently of the renderer.
	// Keep vanilla's exact hash, including layers beyond the visible prefix.
	@Unique
	private volatile Integer crashcushion$fullHash;

	@ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
	private static List<BannerPatternLayers.Layer> crashcushion$freezeLongList(List<BannerPatternLayers.Layer> layers) {
		return layers.size() > BannerGuard.DRAWN && CrashCushion.onClientThread() ? List.copyOf(layers) : layers;
	}

	@WrapMethod(method = "hashCode")
	private int crashcushion$hashOnce(Operation<Integer> original) {
		if (!Config.bannerGuard || !CrashCushion.onClientThread() || ((BannerPatternLayers) (Object) this).layers().size() <= BannerGuard.DRAWN)
			return original.call();
		Integer hash = crashcushion$fullHash;
		if (hash == null) crashcushion$fullHash = hash = original.call();
		return hash;
	}

	@Unique
	private BannerPatternLayers crashcushion$trimmed;

	@Override
	public BannerPatternLayers crashcushion$trimmed() {
		return crashcushion$trimmed;
	}

	@Override
	public void crashcushion$setTrimmed(BannerPatternLayers layers) {
		crashcushion$trimmed = layers;
	}
}
