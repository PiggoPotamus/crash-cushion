package com.crashcushion.mixin.screen;

import com.crashcushion.config.Config;
import com.crashcushion.guard.screen.CachedList;
import com.crashcushion.guard.text.TextGuard;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Collection;
import java.util.Comparator;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// Clip HUD text separately so large text displays can keep their own limit.
@Mixin(Hud.class)
public abstract class HudMixin {
	@Unique private static final int MAX_HEALTH = 2048;
	@Unique private static final int MAX_SIDEBAR_SCORES = 100;

	@Shadow @Final private static Comparator<PlayerScoreEntry> SCORE_DISPLAY_ORDER;

	// The sidebar rebuilds an entry for every tracked score each frame, see CachedList.
	@WrapOperation(
		method = "displayScoreboardSidebar",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/scores/Scoreboard;listPlayerScores(Lnet/minecraft/world/scores/Objective;)Ljava/util/Collection;"
		)
	)
	private Collection<PlayerScoreEntry> crashcushion$cacheSidebar(Scoreboard scoreboard, Objective objective,
			Operation<Collection<PlayerScoreEntry>> original) {
		return CachedList.SIDEBAR.get(objective, () -> crashcushion$first(original.call(scoreboard, objective)));
	}

	// The game sorts what it gets each frame and shows 15. Some more, for mods that make it longer.
	@Unique
	private static Collection<PlayerScoreEntry> crashcushion$first(Collection<PlayerScoreEntry> scores) {
		if (scores.size() <= MAX_SIDEBAR_SCORES) return scores;
		return scores.stream().filter(score -> !score.isHidden()).sorted(SCORE_DISPLAY_ORDER).limit(MAX_SIDEBAR_SCORES).toList();
	}

	// Team prefixes and suffixes are added after ownerName. Scores can also be custom text.
	@ModifyExpressionValue(
		method = "lambda$displayScoreboardSidebar$1",
		at = {
			@At(value = "INVOKE", target = "Lnet/minecraft/world/scores/PlayerTeam;formatNameForTeam(Lnet/minecraft/world/scores/Team;Lnet/minecraft/network/chat/Component;)Lnet/minecraft/network/chat/MutableComponent;"),
			@At(value = "INVOKE", target = "Lnet/minecraft/world/scores/PlayerScoreEntry;formatValue(Lnet/minecraft/network/chat/numbers/NumberFormat;)Lnet/minecraft/network/chat/MutableComponent;")
		}
	)
	private MutableComponent crashcushion$sidebarText(MutableComponent text) {
		return TextGuard.clipScore(text);
	}

	@ModifyVariable(method = "setTitle", at = @At("HEAD"), argsOnly = true)
	private Component crashcushion$title(Component text) {
		return TextGuard.clipTitle(text);
	}

	@ModifyVariable(method = "setSubtitle", at = @At("HEAD"), argsOnly = true)
	private Component crashcushion$subtitle(Component text) {
		return TextGuard.clipTitle(text);
	}

	@ModifyVariable(method = "setOverlayMessage", at = @At("HEAD"), argsOnly = true)
	private Component crashcushion$actionBar(Component text) {
		return TextGuard.clipTitle(text);
	}

	// one heart is drawn for every 2 health, however much the server says you have
	@ModifyExpressionValue(method = "extractPlayerHealth", at = {
		@At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getHealth()F"),
		@At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getAbsorptionAmount()F")
	})
	private float crashcushion$limitHearts(float health) {
		return Config.vanillaCrashFixes ? Math.min(health, MAX_HEALTH) : health;
	}

	// the held item's name above the hotbar
	@ModifyExpressionValue(
		method = "extractSelectedItemName",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;")
	)
	private Component crashcushion$heldName(Component text) {
		return TextGuard.clipHud(text);
	}
}
