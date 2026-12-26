package com.crashcushion.mixin;

import com.crashcushion.guard.CrowdGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Level.class)
public abstract class CrowdMixin {
	@WrapMethod(method = "getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;")
	private List<Entity> crashcushion$limitTime(Entity except, AABB box, Predicate<? super Entity> selector, Operation<List<Entity>> original) {
		if (!((Level) (Object) this).isClientSide()) return original.call(except, box, selector);
		return CrowdGuard.near(except, () -> original.call(except, box, selector));
	}
}
