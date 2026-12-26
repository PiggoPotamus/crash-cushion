package com.crashcushion.guard;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.crashcushion.CrashCushion;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.jspecify.annotations.Nullable;

// Decides whether the client may read a text at all, and shortens text that is drawn in full every
// frame. The size of a text is worked out by TextCost before anything reads it, so readers are never
// replaced and other mods can put their own around the same text.
public final class TextGuard {
	// Whoever is reading an approved text right now. Only used on the client thread.
	private static @Nullable Object approved;

	private TextGuard() {}

	// ------------------------------------------------------------------ clipping drawn-in-full text

	// Returns text cut to at most max characters, keeping the colours of the part that survives and
	// marking the cut with a grey ellipsis. Short text is returned untouched.
	public static @Nullable Component clip(@Nullable Component text, int max) {
		if (text == null || length(text, max) <= max) return text;
		MutableComponent out = Component.empty();
		int[] budget = {max};
		text.visit((style, run) -> {
			String head = head(run, Math.min(run.length(), budget[0]));
			if (!head.isEmpty()) out.append(Component.literal(head).setStyle(style));
			budget[0] -= run.length();
			return budget[0] > 0 ? Optional.empty() : FormattedText.STOP_ITERATION;
		}, Style.EMPTY);
		return out.append(Component.literal("...").withStyle(ChatFormatting.DARK_GRAY));
	}

	// A prefix that never splits a surrogate pair in half.
	private static String head(String text, int end) {
		if (end < text.length() && end > 0 && Character.isHighSurrogate(text.charAt(end - 1))) end--;
		return text.substring(0, end);
	}

	// The F3 overlay draws raw strings that include legacy section codes. Each line and each column
	// has its own limit, applied before any width measuring and without disturbing the source lists.
	public static List<String> debugLines(List<String> lines) {
		if (!Config.textGuard) return lines;
		int keep = Math.min(lines.size(), 256);
		List<String> edited = null;
		int columnLeft = 16384;
		for (int i = 0; i < keep; i++) {
			String line = lines.get(i);
			if (columnLeft == 0) {
				keep = i;
				break;
			}
			int cap = Math.min(columnLeft, Config.debugLineMaxLength);
			if (line != null && line.length() > cap) {
				if (edited == null) edited = new ArrayList<>(lines.subList(0, keep));
				String start = head(line, cap);
				if (start.endsWith("\u00a7")) start = start.substring(0, start.length() - 1);
				edited.set(i, start + "\u00a7r...");
			}
			if (line != null) columnLeft -= Math.min(cap, line.length());
		}
		if (edited == null && keep == lines.size()) return lines;
		Alert.TEXT.hit();
		return (edited == null ? lines : edited).subList(0, keep);
	}

	// Character count, abandoned as soon as it passes max. A lone plain literal is answered directly.
	public static int length(Component text, int max) {
		if (text.getContents() instanceof PlainTextContents plain && text.getSiblings().isEmpty()
				&& plain.text().length() <= Config.textMaxLiteralCharacters) {
			return plain.text().length();
		}
		int[] seen = {0};
		text.visit(run -> {
			seen[0] += run.length();
			return seen[0] > max ? FormattedText.STOP_ITERATION : Optional.empty();
		});
		return seen[0];
	}

	public static @Nullable Component clipHud(@Nullable Component text) {
		return clipTo(text, Config.hudTextMaxLength);
	}

	public static @Nullable Component clipTabHeader(@Nullable Component text) {
		return clipTo(text, Math.min(Config.tabHeaderMaxLength, Config.hudTextMaxLength));
	}

	public static MutableComponent clipScore(MutableComponent text) {
		return (MutableComponent) clipScoreboard(text);
	}

	public static @Nullable Component clipNameTag(@Nullable Component text) {
		return clipTo(text, Config.nameTagMaxLength);
	}

	public static @Nullable Component clipScoreboard(@Nullable Component text) {
		return Config.nameLimits && CrashCushion.onClientThread() ? clip(text, Config.scoreboardMaxLength) : text;
	}

	public static @Nullable Component clipTabName(@Nullable Component text) {
		return Config.nameLimits && CrashCushion.onClientThread() ? clip(text, Config.tabNameMaxLength) : text;
	}

	private static @Nullable Component clipTo(@Nullable Component text, int max) {
		if (!Config.textGuard) return text;
		Component clipped = clip(text, max);
		if (clipped != text) Alert.TEXT.hit();
		return clipped;
	}

	// ------------------------------------------------------------------ measuring before a read

	private static boolean on() {
		return Config.textGuard && CrashCushion.onClientThread();
	}

	// Text read by the same reader as an approved text is part of it, and was already counted.
	public static boolean checksComponent(Object reader) {
		return Config.textGuardEverywhere && on() && reader != approved;
	}

	public static boolean checksTranslation(Object reader) {
		return on() && reader != approved;
	}

	public static Object approve(@Nullable Object reader) {
		Object before = approved;
		approved = reader;
		return before;
	}

	// The warning to show instead of this text, or null if it is fine to read.
	public static @Nullable String problem(Component component, boolean obfuscated) {
		return warning(TextCost.of(component, obfuscated));
	}

	public static @Nullable String problem(TranslatableContents translation, boolean obfuscated) {
		return warning(TextCost.of(translation, obfuscated));
	}

	public static Component protect(Component component) {
		String warning = on() ? problem(component, false) : null;
		return warning == null ? component : Component.literal(warning).withStyle(ChatFormatting.RED);
	}

	private static @Nullable String warning(TextCost.Result result) {
		if (result == TextCost.Result.FINE) return null;
		Alert.TEXT.hit();
		return result == TextCost.Result.BAD_TRANSLATION
			? Language.getInstance().getOrDefault("crashcushion.translation", "Translation crash blocked")
			: Language.getInstance().getOrDefault("crashcushion.alert.TEXT", "Oversized text blocked");
	}
}
