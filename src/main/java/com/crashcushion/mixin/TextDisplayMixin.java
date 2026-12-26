package com.crashcushion.mixin;

import com.crashcushion.guard.TextDisplayGuard;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

// remembers how many letters a text display's laid-out text has, so it's counted once, not every frame
@Mixin(Display.TextDisplay.class)
public abstract class TextDisplayMixin implements TextDisplayGuard.Cost {
	@Shadow private Display.TextDisplay.CachedInfo clientDisplayCache;
	@Unique private Object crashcushion$costOf;
	@Unique private int crashcushion$cost;

	@Override
	public boolean crashcushion$hasCache() {
		return this.clientDisplayCache != null;
	}

	@Override
	public int crashcushion$cost(Display.TextDisplay.CachedInfo info) {
		if (info != this.crashcushion$costOf) {
			this.crashcushion$cost = TextDisplayGuard.count(info);
			this.crashcushion$costOf = info;
		}
		return this.crashcushion$cost;
	}
}
