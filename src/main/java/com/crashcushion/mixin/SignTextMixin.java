package com.crashcushion.mixin;

import com.crashcushion.guard.BlockEntityGuard;
import net.minecraft.world.level.block.entity.SignText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

// see BlockEntityGuard.drawSignText
@Mixin(SignText.class)
public abstract class SignTextMixin implements BlockEntityGuard.Letters {
	@Unique private int crashcushion$letters = -1;

	@Override
	public int crashcushion$letters() {
		if (crashcushion$letters < 0) crashcushion$letters = BlockEntityGuard.letters((SignText) (Object) this);
		return crashcushion$letters;
	}
}
