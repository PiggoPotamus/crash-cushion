package com.crashcushion.mixin;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.crashcushion.CrashCushion;
import com.crashcushion.guard.TextGuard;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
public abstract class ItemStackTooltipMixin {
	@ModifyReturnValue(method = "getTooltipLines", at = @At("RETURN"))
	private List<Component> crashcushion$clipLines(List<Component> lines) {
		if (!Config.textGuard || !CrashCushion.onClientThread()) return lines;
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
			cut |= clipped != line;
			kept.add(clipped);
		}
		if (!cut) return lines;
		Alert.TEXT.hit();
		return kept;
	}
}
