package com.crashcushion.mixin.entity;

import com.crashcushion.guard.entity.CrowdGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Level.class)
public abstract class CrowdMixin {
	@WrapMethod(
		method = "getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"
	)
	private List<Entity> crashcushion$limitTime(Entity except, AABB box, Predicate<? super Entity> selector,
			Operation<List<Entity>> original) {
		if (!((Level) (Object) this).isClientSide()) return original.call(except, box, selector);
		return CrowdGuard.near(except, () -> original.call(except, box, selector),
			() -> CrowdGuard.onlyYou(EntityTypeTest.forClass(Entity.class), box, entity -> entity != except && selector.test(entity)));
	}

	// geysers use this one
	@WrapMethod(
		method = "getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"
	)
	private <T extends Entity> List<T> crashcushion$limitTimeOfType(EntityTypeTest<Entity, T> type, AABB box,
			Predicate<? super T> selector, Operation<List<T>> original) {
		if (!((Level) (Object) this).isClientSide()) return original.call(type, box, selector);
		return CrowdGuard.near(null, () -> original.call(type, box, selector), () -> CrowdGuard.onlyYou(type, box, selector));
	}

	@WrapMethod(method = "tickBlockEntities")
	private void crashcushion$blocks(Operation<Void> original) {
		if (((Level) (Object) this).isClientSide()) CrowdGuard.during(original::call);
		else original.call();
	}
}
