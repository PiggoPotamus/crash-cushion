package com.crashcushion.mixin.text;

import java.util.List;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(TranslatableContents.class)
public interface TranslatableContentsAccessor {
	@Invoker("decompose")
	void crashcushion$decompose();

	@Accessor("decomposedParts")
	List<FormattedText> crashcushion$parts();
}
