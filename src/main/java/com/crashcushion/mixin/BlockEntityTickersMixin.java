package com.crashcushion.mixin;

import com.crashcushion.Config;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Iterator;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Vanilla takes broken block entities out of its list one by one, and moves everything behind them each time.
// Replacing a room of spawners took half a second for that. After the first few, all others go at once.
@Mixin(Level.class)
public abstract class BlockEntityTickersMixin {
	@Unique private static final int crashcushion$ONE_BY_ONE = 32;

	@Shadow @Final protected List<TickingBlockEntity> blockEntityTickers;

	@Unique private int crashcushion$removed;

	@WrapOperation(method = "tickBlockEntities", at = @At(value = "INVOKE", target = "Ljava/util/Iterator;remove()V"))
	private void crashcushion$removeLater(Iterator<TickingBlockEntity> iterator, Operation<Void> original) {
		if (!Config.vanillaCrashFixes || crashcushion$removed < crashcushion$ONE_BY_ONE) original.call(iterator);
		crashcushion$removed++;
	}

	@Inject(method = "tickBlockEntities", at = @At("RETURN"))
	private void crashcushion$removeTogether(CallbackInfo ci) {
		if (crashcushion$removed > crashcushion$ONE_BY_ONE) blockEntityTickers.removeIf(TickingBlockEntity::isRemoved);
		crashcushion$removed = 0;
	}
}
