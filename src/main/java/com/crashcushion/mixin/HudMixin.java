package com.crashcushion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.crashcushion.Config;
import com.crashcushion.guard.ScoreboardGuard;
import com.crashcushion.guard.TextGuard;
import java.util.Collection;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// Clip HUD text separately so large text displays can keep their own limit.
@Mixin(Hud.class)
public abstract class HudMixin {
	// The sidebar rebuilds an entry for every tracked score each frame. Serve a cached list that is
	// only rebuilt after a client-side score change, so a huge objective can't tank the frame rate.
	@WrapOperation(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/scores/Scoreboard;listPlayerScores(Lnet/minecraft/world/scores/Objective;)Ljava/util/Collection;"))
	private Collection<PlayerScoreEntry> crashcushion$cacheSidebar(Scoreboard scoreboard, Objective objective, Operation<Collection<PlayerScoreEntry>> original) {
		return ScoreboardGuard.sidebarScores(scoreboard, objective, original);
	}

	// Team prefixes and suffixes are added after ownerName. Scores can also be custom text.
	@ModifyExpressionValue(method = "lambda$displayScoreboardSidebar$1", at = {
		@At(value = "INVOKE", target = "Lnet/minecraft/world/scores/PlayerTeam;formatNameForTeam(Lnet/minecraft/world/scores/Team;Lnet/minecraft/network/chat/Component;)Lnet/minecraft/network/chat/MutableComponent;"),
		@At(value = "INVOKE", target = "Lnet/minecraft/world/scores/PlayerScoreEntry;formatValue(Lnet/minecraft/network/chat/numbers/NumberFormat;)Lnet/minecraft/network/chat/MutableComponent;")
	})
	private MutableComponent crashcushion$sidebarText(MutableComponent text) {
		return TextGuard.clipScore(text);
	}

	@ModifyVariable(method = "setTitle", at = @At("HEAD"), argsOnly = true)
	private Component crashcushion$title(Component text) {
		return TextGuard.clipHud(text);
	}

	@ModifyVariable(method = "setSubtitle", at = @At("HEAD"), argsOnly = true)
	private Component crashcushion$subtitle(Component text) {
		return TextGuard.clipHud(text);
	}

	@ModifyVariable(method = "setOverlayMessage", at = @At("HEAD"), argsOnly = true)
	private Component crashcushion$actionBar(Component text) {
		return TextGuard.clipHud(text);
	}

	// one heart is drawn for every 2 health, however much the server says you have
	@ModifyExpressionValue(method = "extractPlayerHealth", at = {
		@At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getHealth()F"),
		@At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getAbsorptionAmount()F")
	})
	private float crashcushion$limitHearts(float health) {
		return Config.vanillaCrashFixes ? Math.min(health, Config.maxHealthDrawn) : health;
	}

	// The hunger bar shakes every "food * 3 + 1" ticks. With just the right huge number that overflows
	// to 0 and vanilla divides by it.
	@ModifyExpressionValue(method = "extractFood", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/food/FoodData;getFoodLevel()I"))
	private int crashcushion$limitFood(int food) {
		return Config.vanillaCrashFixes ? Math.clamp(food, 0, 1000) : food;
	}

	// the held item's name above the hotbar
	@ModifyExpressionValue(method = "extractSelectedItemName", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;"))
	private Component crashcushion$heldName(Component text) {
		return TextGuard.clipHud(text);
	}
}
