package com.crashcushion.mixin;

import com.crashcushion.guard.TextGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// It has its own way to get them, see ScreenMixin.
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeTooltipMixin {
	@WrapOperation(method = "getTooltipFromContainerItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getTooltipLines(Lnet/minecraft/world/item/Item$TooltipContext;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/TooltipFlag;)Ljava/util/List;"))
	private List<Component> crashcushion$hover(ItemStack item, Item.TooltipContext context, Player player, TooltipFlag flag, Operation<List<Component>> original) {
		var before = TextGuard.reading(TextGuard.Source.TOOLTIP);
		try {
			return original.call(item, context, player, flag);
		} finally {
			TextGuard.reading(before);
		}
	}
}
