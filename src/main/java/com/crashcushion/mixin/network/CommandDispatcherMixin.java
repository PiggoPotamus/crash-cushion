package com.crashcushion.mixin.network;

import com.crashcushion.guard.network.CommandGuard;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.CommandNode;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// see CommandGuard
@Mixin(value = CommandDispatcher.class, remap = false)
public abstract class CommandDispatcherMixin<S> {
	@Inject(method = "parse(Lcom/mojang/brigadier/StringReader;Ljava/lang/Object;)Lcom/mojang/brigadier/ParseResults;", at = @At("HEAD"))
	private void crashcushion$start(CallbackInfoReturnable<ParseResults<S>> cir) {
		CommandGuard.startReading();
	}

	@Inject(method = "parseNodes", at = @At("HEAD"), cancellable = true)
	private void crashcushion$limit(CommandNode<S> node, StringReader reader, CommandContextBuilder<S> context,
			CallbackInfoReturnable<ParseResults<S>> cir) {
		if (CommandGuard.stopReading()) cir.setReturnValue(new ParseResults<>(context, reader, Map.of()));
	}

	@Inject(method = "parseNodes", at = @At("RETURN"))
	private void crashcushion$done(CallbackInfoReturnable<ParseResults<S>> cir) {
		CommandGuard.doneReading();
	}

	@WrapOperation(
		method = "parseNodes",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/brigadier/tree/CommandNode;parse(Lcom/mojang/brigadier/StringReader;Lcom/mojang/brigadier/context/CommandContextBuilder;)V"
		)
	)
	private void crashcushion$parse(CommandNode<S> node, StringReader reader, CommandContextBuilder<S> context,
			Operation<Void> original) throws CommandSyntaxException {
		try {
			original.call(node, reader, context);
		} catch (StackOverflowError e) {
			throw CommandGuard.tooDeep(e);
		}
	}

	@WrapOperation(
		method = "getCompletionSuggestions(Lcom/mojang/brigadier/ParseResults;I)Ljava/util/concurrent/CompletableFuture;",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/brigadier/tree/CommandNode;listSuggestions(Lcom/mojang/brigadier/context/CommandContext;Lcom/mojang/brigadier/suggestion/SuggestionsBuilder;)Ljava/util/concurrent/CompletableFuture;"
		)
	)
	private CompletableFuture<Suggestions> crashcushion$suggest(CommandNode<S> node, CommandContext<S> context,
			SuggestionsBuilder builder,
			Operation<CompletableFuture<Suggestions>> original) throws CommandSyntaxException {
		try {
			return original.call(node, context, builder);
		} catch (StackOverflowError e) {
			throw CommandGuard.tooDeep(e);
		}
	}
}
