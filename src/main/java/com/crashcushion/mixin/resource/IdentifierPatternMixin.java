package com.crashcushion.mixin.resource;

import com.crashcushion.guard.resource.FilterGuard;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import net.minecraft.util.IdentifierPattern;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Used to hide files of other packs and to leave out textures.
@Mixin(IdentifierPattern.class)
public abstract class IdentifierPatternMixin {
	@Shadow @Final @Mutable private Predicate<String> namespacePredicate;
	@Shadow @Final @Mutable private Predicate<String> pathPredicate;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void crashcushion$limit(Optional<Pattern> namespace, Optional<Pattern> path, CallbackInfo ci) {
		if (namespace.isPresent()) namespacePredicate = FilterGuard.limit(namespace.get());
		if (path.isPresent()) pathPredicate = FilterGuard.limit(path.get());
	}
}
