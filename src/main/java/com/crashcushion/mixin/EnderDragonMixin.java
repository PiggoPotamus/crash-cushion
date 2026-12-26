package com.crashcushion.mixin;

import com.crashcushion.Config;
import com.crashcushion.guard.DragonGuard;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnderDragon.class)
public abstract class EnderDragonMixin {
	@Inject(method = "tickDeath", at = @At("HEAD"))
	private void crashcushion$fixDeathTime(CallbackInfo ci) {
		if (!Config.dragonFix) return;
		EnderDragon self = (EnderDragon) (Object) this;
		if (self.level().isClientSide()) self.dragonDeathTime = DragonGuard.beforeTick(self.dragonDeathTime);
	}

	@Inject(method = "tickDeath", at = @At("TAIL"))
	private void crashcushion$removeOnClient(CallbackInfo ci) {
		if (!Config.dragonFix) return;
		EnderDragon self = (EnderDragon) (Object) this;
		// the client never removes dragons itself; if the server doesn't either, drop it locally
		if (self.dragonDeathTime >= DragonGuard.DEATH_TICKS && self.level() instanceof ClientLevel level) {
			level.removeEntity(self.getId(), Entity.RemovalReason.KILLED);
		}
	}
}
