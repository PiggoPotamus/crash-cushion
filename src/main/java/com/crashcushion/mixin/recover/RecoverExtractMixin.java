package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.Broken;
import com.crashcushion.guard.recover.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// see FreezeGuard
@Mixin(LevelExtractor.class)
public abstract class RecoverExtractMixin {
	// The first part may only leave a gap if the second one is there to skip it.
	@Unique private static boolean crashcushion$skipsGaps;

	@WrapOperation(
		method = "extractVisibleEntities",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractEntity(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"
		)
	)
	private EntityRenderState crashcushion$extract(LevelExtractor extractor, Entity entity, float partialTick,
			Operation<EntityRenderState> original) {
		if (!crashcushion$skipsGaps) {
			// This frame is lost, but the entity still goes.
			try {
				return original.call(extractor, entity, partialTick);
			} catch (Throwable e) {
				FreezeGuard.blame(() -> Broken.drawnEntity(entity.getId()));
				throw e;
			}
		}
		EntityRenderState[] state = {null};
		if (!FreezeGuard.visual(() -> Broken.drawnEntity(entity.getId()),
			() -> state[0] = original.call(extractor, entity, partialTick))) return null;
		return state[0];
	}

	@WrapOperation(method = "extractVisibleEntities", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z"))
	private boolean crashcushion$skipBroken(List<Object> states, Object state, Operation<Boolean> original) {
		crashcushion$skipsGaps = true;
		return state != null && original.call(states, state);
	}
}
