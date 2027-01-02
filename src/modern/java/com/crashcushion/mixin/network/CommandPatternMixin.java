package com.crashcushion.mixin.network;

import com.crashcushion.guard.network.CommandGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.brigadier.StringReader;
import java.util.regex.Matcher;
import net.minecraft.commands.arguments.PatternStringArgument;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Since 26.4 a server's commands can have a pattern for what you type, and it's tried after every key.
@Mixin(PatternStringArgument.class)
public abstract class CommandPatternMixin {
	@WrapOperation(
		method = "parse(Lcom/mojang/brigadier/StringReader;)Ljava/lang/String;",
		at = @At(value = "INVOKE", target = "Ljava/util/regex/Matcher;lookingAt()Z")
	)
	private boolean crashcushion$limit(Matcher matcher, Operation<Boolean> original, @Local(argsOnly = true) StringReader reader) {
		return CommandGuard.matches(matcher, reader.getString(), () -> original.call(matcher));
	}
}
