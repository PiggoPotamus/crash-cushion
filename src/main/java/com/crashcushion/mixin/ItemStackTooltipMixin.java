package com.crashcushion.mixin;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.crashcushion.CrashCushion;
import com.crashcushion.guard.TextGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemStack.class)
public abstract class ItemStackTooltipMixin {
	@WrapMethod(method = "getTooltipLines")
	private List<Component> crashcushion$tooltip(Item.TooltipContext context, Player player, TooltipFlag flag, Operation<List<Component>> original) {
		if (!Config.textGuard || !CrashCushion.onClientThread()) return original.call(context, player, flag);
		var before = TextGuard.beginTooltip();
		try {
			return crashcushion$clipLines(original.call(context, player, flag));
		} finally {
			TextGuard.reading(before);
		}
	}

	@Unique
	private static List<Component> crashcushion$clipLines(List<Component> lines) {
		List<Component> kept = new ArrayList<>(lines.size());
		boolean cut = false;
		int total = 0;
		for (Component line : lines) {
			int max = Config.tooltipLineMaxLength;
			total += Math.min(TextGuard.length(line, max), max);
			if (total > Config.tooltipMaxLength) {
				int more = lines.size() - kept.size();
				kept.add(Component.translatable("crashcushion.more", more).withStyle(ChatFormatting.DARK_GRAY));
				cut = true;
				break;
			}
			Component clipped = TextGuard.clip(line, max);
			if (clipped != line) cut = true;
			kept.add(clipped);
		}
		if (!cut) return lines;
		TextGuard.hit(Alert.TEXT_CUT);
		return kept;
	}
}
