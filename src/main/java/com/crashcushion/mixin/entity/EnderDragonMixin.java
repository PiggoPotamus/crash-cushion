package com.crashcushion.mixin.entity;

import com.crashcushion.config.Config;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The client never removes dead dragons itself. If the server doesn't either, they get more light rays every tick.
@Mixin(EnderDragon.class)
public abstract class EnderDragonMixin {
	@Inject(method = "tickDeath", at = @At("TAIL"))
	private void crashcushion$removeOnClient(CallbackInfo ci) {
		EnderDragon self = (EnderDragon) (Object) this;
		if (Config.dragonFix && self.dragonDeathTime >= 200 && self.level() instanceof ClientLevel level) {
			level.removeEntity(self.getId(), Entity.RemovalReason.KILLED);
		}
	}
}
