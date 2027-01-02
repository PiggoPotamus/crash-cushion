package com.crashcushion.mixin.item;

import com.crashcushion.CrashCushion;
import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.item.ItemGuard;
import com.crashcushion.guard.text.TextGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
public abstract class ItemStackTooltipMixin {
	@WrapMethod(method = "getTooltipLines")
	private List<Component> crashcushion$tooltip(Item.TooltipContext context, Player player, TooltipFlag flag,
			Operation<List<Component>> original) {
		if (!Config.textGuard || !CrashCushion.onClientThread()) return original.call(context, player, flag);
		var before = TextGuard.beginTooltip();
		try {
			return crashcushion$clipLines(original.call(context, player, flag));
		} finally {
			TextGuard.reading(before);
		}
	}

	// The lines are cut when all of them are there. A potion can have a million effects, and they're all
	// made again every frame, so stop in the middle.
	@WrapOperation(
		method = "getTooltipLines",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/item/ItemStack;addDetailsToTooltip(Lnet/minecraft/world/item/Item$TooltipContext;Lnet/minecraft/world/item/component/TooltipDisplay;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/TooltipFlag;Ljava/util/function/Consumer;)V"
		)
	)
	private void crashcushion$stopInTime(ItemStack item, Item.TooltipContext context, TooltipDisplay display,
			Player player, TooltipFlag flag, Consumer<Component> lines, Operation<Void> original) {
		if (!Config.textGuard || !CrashCushion.onClientThread()) {
			original.call(item, context, display, player, flag, lines);
			return;
		}
		int[] made = {0};
		try {
			original.call(item, context, display, player, flag, (Consumer<Component>) line -> {
				lines.accept(line);
				made[0] += 1 + line.getSiblings().size() / 16;
				if (made[0] > ItemGuard.MAX_TOOLTIP_LINES) throw ItemGuard.TooltipFull.STOP;
			});
		} catch (ItemGuard.TooltipFull full) {
			// what's there is more than fits on any screen
		}
	}

	@Unique
	private static List<Component> crashcushion$clipLines(List<Component> lines) {
		List<Component> kept = new ArrayList<>(lines.size());
		Why cut = null;
		int total = 0;
		int max = Config.tooltipLineMaxLength;
		for (Component line : lines) {
			total += Math.min(TextGuard.length(line, max), max);
			if (total > Config.tooltipMaxLength) {
				kept.add(Component.translatable("crashcushion.more", lines.size() - kept.size()).withStyle(ChatFormatting.DARK_GRAY));
				cut = Why.TOOLTIP;
				break;
			}
			Component clipped = TextGuard.clip(line, max);
			if (clipped != line) cut = Why.TOOLTIP_LINE;
			kept.add(clipped);
		}
		if (cut == null) return lines;
		TextGuard.hit(Alert.TEXT_CUT, cut);
		return kept;
	}
}
