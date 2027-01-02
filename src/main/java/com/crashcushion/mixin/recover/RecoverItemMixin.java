package com.crashcushion.mixin.recover;

import com.crashcushion.guard.recover.FreezeGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

// Works out what an item looks like, wherever it's drawn. One that can't be drawn in your hotbar or hand
// would crash every frame, so only the item is left out.
@Mixin(ItemModelResolver.class)
public abstract class RecoverItemMixin {
	@WrapMethod(method = "appendItemLayers")
	private void crashcushion$skipBroken(ItemStackRenderState output, ItemStack item, ItemDisplayContext context,
			@Nullable Level level, @Nullable ItemOwner owner, int seed, Operation<Void> original) {
		try {
			original.call(output, item, context, level, owner, seed);
		} catch (Throwable e) {
			if (!FreezeGuard.skip(e)) throw e;
			output.clear();
		}
	}
}
