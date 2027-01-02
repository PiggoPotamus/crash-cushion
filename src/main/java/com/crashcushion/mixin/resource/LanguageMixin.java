package com.crashcushion.mixin.resource;

import com.crashcushion.config.Config;
import com.crashcushion.guard.resource.PackLimits;
import com.google.gson.JsonParseException;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.io.IOException;
import java.io.InputStream;
import java.util.function.BiConsumer;
import net.minecraft.locale.Language;
import org.spongepowered.asm.mixin.Mixin;

// One bad language file stops all of them from loading, so there's only English and no text from packs or mods.
// Vanilla skips the file for other errors, but not for this kind.
@Mixin(Language.class)
public abstract class LanguageMixin {
	@WrapMethod(method = "loadFromJson")
	private static void crashcushion$skipBad(InputStream stream, BiConsumer<String, String> output,
			Operation<Void> original) throws IOException {
		try {
			original.call(PackLimits.text(stream), output);
		} catch (JsonParseException e) {
			if (!Config.packFixes) throw e;
			throw new IOException("Bad language file", e);
		}
	}
}
