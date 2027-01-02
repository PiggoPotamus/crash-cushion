package com.crashcushion.mixin.entity;

import com.crashcushion.config.Config;
import com.crashcushion.guard.text.TextDisplayGuard;
import com.crashcushion.guard.text.TextGuard;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

// remembers how many letters a text display's laid-out text has, so it's counted once, not every frame
@Mixin(Display.TextDisplay.class)
public abstract class TextDisplayMixin implements TextDisplayGuard.Cost {
	@Shadow private Display.TextDisplay.CachedInfo clientDisplayCache;
	@Shadow private Display.TextDisplay.TextRenderState textRenderState;
	@Shadow @Final private static EntityDataAccessor<Byte> DATA_STYLE_FLAGS_ID;
	@Unique private Object crashcushion$costOf;
	@Unique private boolean crashcushion$seeThrough;
	@Unique private int crashcushion$cost;
	@Unique private int crashcushion$fontVersion;
	@Unique private int crashcushion$weight;
	@Unique private int crashcushion$settings = Config.textVersion;

	@Override
	public boolean crashcushion$hasCache() {
		return this.clientDisplayCache != null;
	}

	@Override
	public int crashcushion$parts() {
		return this.textRenderState == null ? 0 : TextGuard.size(this.textRenderState.text());
	}

	@Override
	public void crashcushion$checkSettings() {
		if (this.crashcushion$settings == Config.textVersion) return;
		this.crashcushion$settings = Config.textVersion;
		this.clientDisplayCache = null;
	}

	@Override
	public int crashcushion$cost(Display.TextDisplay.CachedInfo info) {
		byte flags = ((Display) (Object) this).getEntityData().get(DATA_STYLE_FLAGS_ID);
		boolean seeThrough = (flags & Display.TextDisplay.FLAG_SEE_THROUGH) != 0;
		if (info != this.crashcushion$costOf || seeThrough != this.crashcushion$seeThrough
				|| this.crashcushion$fontVersion != TextGuard.fontVersion || this.crashcushion$weight != Config.textDisplayObfuscatedCost) {
			this.crashcushion$cost = TextDisplayGuard.count(info, seeThrough);
			this.crashcushion$seeThrough = seeThrough;
			this.crashcushion$costOf = info;
			this.crashcushion$fontVersion = TextGuard.fontVersion;
			this.crashcushion$weight = Config.textDisplayObfuscatedCost;
		}
		return this.crashcushion$cost;
	}
}
