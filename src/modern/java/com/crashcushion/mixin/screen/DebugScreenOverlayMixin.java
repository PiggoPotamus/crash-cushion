package com.crashcushion.mixin.screen;

import com.crashcushion.guard.text.TextGuard;
import java.util.List;
import net.minecraft.client.gui.components.debug.DebugColumn;
import net.minecraft.client.gui.components.debug.DebugGroupContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(DebugColumn.class)
public abstract class DebugScreenOverlayMixin {
	@ModifyVariable(method = "add", at = @At("HEAD"), argsOnly = true)
	private DebugGroupContents crashcushion$clipGroup(DebugGroupContents group) {
		List<String> lines = TextGuard.debugLines(group.lines());
		if (lines == group.lines()) return group;
		return new DebugGroupContents(group.group(), lines, group.facts(), group.customRenderers());
	}
}
