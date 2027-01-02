package com.crashcushion.mixin.screen;

import com.crashcushion.config.Config;
import com.crashcushion.guard.entity.OldPlayers;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// see OldPlayers. These are only their names, but they stay until you close the game.
@Mixin(PlayerSocialManager.class)
public abstract class PlayerSocialManagerMixin {
	@Shadow @Final private Map<String, UUID> discoveredNamesToUUID;

	@ModifyExpressionValue(method = "<init>", at = {
		@At(value = "INVOKE", target = "Lcom/google/common/collect/Maps;newHashMap()Ljava/util/HashMap;", remap = false),
		@At(value = "NEW", target = "java/util/HashMap")}) // since 26.4
	private HashMap<?, ?> crashcushion$inOrder(HashMap<?, ?> names) {
		return new LinkedHashMap<>();
	}

	@Inject(method = "addPlayer", at = @At("HEAD"))
	private void crashcushion$forget(PlayerInfo player, CallbackInfo ci) {
		if (!Config.vanillaCrashFixes) return;
		this.discoveredNamesToUUID.remove(player.getProfile().name()); // it's the newest again
		OldPlayers.forget(this.discoveredNamesToUUID, Map.Entry::getValue);
	}
}
