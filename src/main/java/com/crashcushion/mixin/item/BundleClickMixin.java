package com.crashcushion.mixin.item;

import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.ReportedException;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;

// See BundleItemMixin. The game only logs this for a normal click, but mods also click while you drag the mouse.
// The server never hears of the click. It can't add it up either, and would stop updating your inventory.
@Mixin(MultiPlayerGameMode.class)
public abstract class BundleClickMixin {
	@WrapMethod(method = "handleContainerInput")
	private void crashcushion$click(int menu, int slot, int button, ContainerInput input, Player player, Operation<Void> original) {
		try {
			original.call(menu, slot, button, input, player);
		} catch (ReportedException e) {
			if (!Config.itemFixes || !(e.getCause() instanceof ArithmeticException)) throw e;
		}
	}
}
