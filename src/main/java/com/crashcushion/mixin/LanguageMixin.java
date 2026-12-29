package com.crashcushion.mixin;

import com.crashcushion.Config;
import com.crashcushion.guard.PackLimits;
import com.google.gson.JsonParseException;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.BiConsumer;
import net.minecraft.locale.Language;
import org.spongepowered.asm.mixin.Mixin;

// One bad language file in a pack took all text in the game with it. Vanilla only skips the file for this kind of error.
@Mixin(Language.class)
public abstract class LanguageMixin {
	@WrapMethod(method = "loadFromJson")
	private static void crashcushion$skipBad(InputStream stream, BiConsumer<String, String> output, Operation<Void> original) throws IOException {
		try {
			original.call(PackLimits.text(stream), output);
		} catch (JsonParseException e) {
			if (!Config.vanillaCrashFixes) throw e;
			throw new IOException("Bad language file", e);
		}
	}
}
