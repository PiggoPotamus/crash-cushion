package com.crashcushion.guard;

import org.jspecify.annotations.Nullable;
import com.crashcushion.Config;
import com.crashcushion.mixin.TranslatableContentsAccessor;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;

// Works out how much text a component turns into without writing it out. A translation can use the
// same argument thousands of times, and that argument can do the same again. Here every argument is
// looked at once and multiplied by how often it appears, so a text of any size is cheap to measure.
final class TextCost {
	enum Result { FINE, TOO_LONG, BAD_TRANSLATION }

	private static final int MAX_PIECES = 250_000;
	private static final int MAX_NESTING = 150;
	private static final int FEW_PARTS = 8;
	private static final Style OBFUSCATED = Style.EMPTY.withObfuscated(true);

	private Result result = Result.FINE;
	private long pieces;
	private long translations;
	private long characters;
	private long weighted;

	// The spot in the text that's being measured while something is asked to read itself out.
	private record Spot(TextCost cost, long times, boolean obfuscated, int nesting, int translationDepth) {}

	private static final ThreadLocal<@Nullable Spot> SPOT = new ThreadLocal<>(); // the search measures on other threads

	// Some contents have more text inside, like what to show instead of a picture. That has to count
	// for the whole text. Started from zero again, each layer looks fine and all of them together never end.
	static boolean partOfMeasured(Component component) {
		Spot at = SPOT.get();
		if (at == null) return false;
		at.cost.component(component, at.times, at.obfuscated, at.nesting + 1, at.translationDepth);
		return true;
	}

	static Result of(Component component, boolean obfuscated) {
		TextCost cost = new TextCost();
		cost.component(component, 1, obfuscated, 0, 0);
		return cost.result;
	}

	static Result of(TranslatableContents translation, boolean obfuscated) {
		TextCost cost = new TextCost();
		cost.translation(translation, 1, obfuscated, 0, 0);
		return cost.result;
	}

	// times: how often this component appears in the finished text
	private void component(Component component, long times, boolean parentObfuscated, int nesting, int translationDepth) {
		pieces(times);
		if (nesting >= MAX_NESTING) stop(Result.TOO_LONG);
		if (result != Result.FINE) return;
		boolean obfuscated = obfuscated(component.getStyle(), parentObfuscated);
		ComponentContents contents = component.getContents();
		if (contents instanceof PlainTextContents plain) {
			characters(plain.text().length(), times, obfuscated);
		} else if (contents instanceof TranslatableContents translation) {
			translation(translation, times, obfuscated, nesting, translationDepth);
		} else {
			Spot before = SPOT.get();
			SPOT.set(new Spot(this, times, obfuscated, nesting, translationDepth));
			try {
				contents.visit(text -> {
					characters(text.length(), times, obfuscated);
					return Optional.empty();
				});
			} finally {
				SPOT.set(before);
			}
		}
		for (Component sibling : component.getSiblings()) {
			if (result != Result.FINE) return;
			component(sibling, times, obfuscated, nesting + 1, translationDepth);
		}
	}

	private void translation(TranslatableContents translation, long times, boolean obfuscated, int nesting, int depth) {
		translations += times;
		if (translations > Config.textMaxTranslationVisits || depth >= Config.textMaxTranslationDepth) stop(Result.BAD_TRANSLATION);
		if (result != Result.FINE) return;
		if (!((Object) translation instanceof TranslatableContentsAccessor parsed)) return;
		parsed.crashcushion$decompose();
		List<FormattedText> parts = parsed.crashcushion$parts();
		if (parts.size() <= FEW_PARTS) {
			few(parts, times, obfuscated, nesting, depth);
			return;
		}
		Map<Component, Integer> arguments = new IdentityHashMap<>();
		for (FormattedText part : parts) {
			pieces(times);
			if (result != Result.FINE) return;
			if (part instanceof Component argument) arguments.merge(argument, 1, Integer::sum);
			else characters(part.getString().length(), times, obfuscated);
		}
		arguments.forEach((argument, uses) -> component(argument, times * uses, obfuscated, nesting + 1, depth + 1));
	}

	// the same without a map, which is slow to make and nearly every translation is this short
	private void few(List<FormattedText> parts, long times, boolean obfuscated, int nesting, int depth) {
		for (FormattedText part : parts) {
			pieces(times);
			if (result != Result.FINE) return;
			if (!(part instanceof Component)) characters(part.getString().length(), times, obfuscated);
		}
		for (int i = 0; i < parts.size(); i++) {
			if (!(parts.get(i) instanceof Component argument)) continue;
			int uses = 0;
			boolean counted = false;
			for (int other = 0; other < parts.size(); other++) {
				if (parts.get(other) != argument) continue;
				counted |= other < i;
				uses++;
			}
			if (!counted) component(argument, times * uses, obfuscated, nesting + 1, depth + 1);
		}
	}

	private void pieces(long amount) {
		FreezeGuard.check();
		pieces += amount;
		if (pieces > MAX_PIECES) stop(Result.TOO_LONG);
	}

	// Written out text may be long, since text display images need it. Copies made by translations
	// and obfuscated letters cost more to draw than they do to send, so those have a smaller limit.
	private void characters(long length, long times, boolean obfuscated) {
		if (!Config.textLengthLimit) return;
		characters += length * times;
		if (characters > Config.textMaxLiteralCharacters) stop(Result.TOO_LONG);
		weighted += obfuscated ? length * times * Config.textObfuscatedWeight : length * (times - 1);
		if (weighted > Config.textMaxCharacters) stop(obfuscated ? Result.TOO_LONG : Result.BAD_TRANSLATION);
	}

	private void stop(Result reason) {
		if (result == Result.FINE) result = reason;
	}

	// a style can turn obfuscation on, turn it off, or leave it to the parent
	private static boolean obfuscated(Style style, boolean parent) {
		if (!parent || style.isEmpty()) return parent || style.isObfuscated();
		return style.applyTo(OBFUSCATED).isObfuscated();
	}
}
