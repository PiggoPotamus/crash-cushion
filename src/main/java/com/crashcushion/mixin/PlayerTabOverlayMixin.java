package com.crashcushion.mixin;

import com.crashcushion.guard.TabListGuard;
import com.crashcushion.guard.TextGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
	// Sorting every listed player each frame to show 80 is cached and rebuilt only after a change.
	@WrapMethod(method = "getPlayerInfos")
	private List<PlayerInfo> crashcushion$cacheTabList(Operation<List<PlayerInfo>> original) {
		return TabListGuard.players(original);
	}

	@ModifyVariable(method = {"setHeader", "setFooter"}, at = @At("HEAD"), argsOnly = true)
	private @Nullable Component crashcushion$clipHeader(@Nullable Component text) {
		return TextGuard.clipTabHeader(text);
	}

	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/scores/ReadOnlyScoreInfo;formatValue(Lnet/minecraft/network/chat/numbers/NumberFormat;)Lnet/minecraft/network/chat/MutableComponent;"))
	private MutableComponent crashcushion$score(MutableComponent score) {
		return TextGuard.clipScore(score);
	}

	@ModifyReturnValue(method = "getNameForDisplay", at = @At("RETURN"))
	private Component crashcushion$clip(Component name) {
		return TextGuard.clipTabName(name);
	}
}
