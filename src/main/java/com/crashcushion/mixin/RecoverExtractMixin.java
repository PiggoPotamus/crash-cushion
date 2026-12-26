package com.crashcushion.mixin;

import com.crashcushion.guard.Broken;
import com.crashcushion.guard.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// see FreezeGuard
@Mixin(LevelExtractor.class)
public abstract class RecoverExtractMixin {
	@WrapOperation(method = "extractVisibleEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractEntity(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"))
	private EntityRenderState crashcushion$extract(LevelExtractor extractor, Entity entity, float partialTick, Operation<EntityRenderState> original) {
		EntityRenderState[] state = {null};
		if (!FreezeGuard.visual(() -> Broken.drawnEntity(entity.getId()), () -> state[0] = original.call(extractor, entity, partialTick))) return null;
		if (state[0] instanceof Broken.Drawn drawn) drawn.crashcushion$setEntity(entity.getId());
		return state[0];
	}

	@WrapOperation(method = "extractVisibleEntities", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z"))
	private boolean crashcushion$skipBroken(List<Object> states, Object state, Operation<Boolean> original) {
		return state != null && original.call(states, state);
	}
}
