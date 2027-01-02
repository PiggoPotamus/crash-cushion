package com.crashcushion.mixin.render;

import com.crashcushion.guard.screen.ScreenEffects;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// Each one is drawn over the whole screen every frame, also when the same one is listed many times.
@Mixin(LocalPlayer.class)
public abstract class PostEffectsMixin {
	@ModifyVariable(method = "setActivePostEffects", at = @At("HEAD"), argsOnly = true)
	private List<Identifier> crashcushion$limitPostEffects(List<Identifier> effects) {
		return ScreenEffects.limitPostEffects(effects);
	}
}
