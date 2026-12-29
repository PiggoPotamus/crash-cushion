package com.crashcushion.mixin;

import com.crashcushion.guard.BlockEntityGuard;
import com.crashcushion.guard.TextGuard;
import net.minecraft.world.level.block.entity.SignText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

// see BlockEntityGuard.drawSignText
@Mixin(SignText.class)
public abstract class SignTextMixin implements BlockEntityGuard.Letters {
	@Unique private int crashcushion$letters;
	@Unique private int crashcushion$countedFor = -1;

	@Override
	public int crashcushion$letters(boolean filtered) {
		int now = TextGuard.fontVersion * 2 + (filtered ? 1 : 0);
		if (crashcushion$countedFor != now) crashcushion$letters = BlockEntityGuard.letters((SignText) (Object) this, filtered);
		crashcushion$countedFor = now;
		return crashcushion$letters;
	}
}
