package com.crashcushion.mixin.block;

import com.crashcushion.CrashCushion;
import com.crashcushion.config.Config;
import com.crashcushion.guard.block.BannerGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(BannerPatternLayers.class)
public abstract class BannerPatternLayersMixin implements BannerGuard.Trimmed {
	// The same number as vanilla's, with the layers that aren't drawn too. It's only worked out once.
	@Unique private volatile Integer crashcushion$fullHash;
	@Unique private BannerPatternLayers crashcushion$trimmed;

	@ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true)
	private static List<BannerPatternLayers.Layer> crashcushion$freezeLongList(List<BannerPatternLayers.Layer> layers) {
		return layers.size() > BannerGuard.DRAWN && CrashCushion.onClientThread() ? List.copyOf(layers) : layers;
	}

	@WrapMethod(method = "hashCode")
	private int crashcushion$hashOnce(Operation<Integer> original) {
		if (!Config.bannerGuard || !CrashCushion.onClientThread()
			|| ((BannerPatternLayers) (Object) this).layers().size() <= BannerGuard.DRAWN)
			return original.call();
		Integer hash = crashcushion$fullHash;
		if (hash == null) crashcushion$fullHash = hash = original.call();
		return hash;
	}

	@Override
	public BannerPatternLayers crashcushion$trimmed() {
		return crashcushion$trimmed;
	}

	@Override
	public void crashcushion$setTrimmed(BannerPatternLayers layers) {
		crashcushion$trimmed = layers;
	}
}
