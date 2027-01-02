package com.crashcushion.mixin.screen;

import com.crashcushion.config.Config;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A subtitle remembers every place its sound played in the last 3 seconds, and goes through all of them for each new one.
@Mixin(targets = "net.minecraft.client.gui.components.SubtitleOverlay$Subtitle")
public abstract class SubtitleMixin {
	@Unique private static final int MAX_PLACES = 256;
	@Shadow @Final private List<?> playedAt;

	@Inject(method = "refresh", at = @At("RETURN"))
	private void crashcushion$forgetOldest(Vec3 place, CallbackInfo ci) {
		if (Config.soundSpamFix && this.playedAt.size() > MAX_PLACES) this.playedAt.remove(0);
	}
}
