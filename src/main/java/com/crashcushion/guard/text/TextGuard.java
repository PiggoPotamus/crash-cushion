package com.crashcushion.guard.text;

import com.crashcushion.CrashCushion;
import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.DrawPass;
import com.google.common.collect.MapMaker;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.locale.Language;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.ObjectContents;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import org.jspecify.annotations.Nullable;

// Decides whether the client may read a text at all, and shortens text that is drawn in full every
// frame. The size of a text is worked out by TextCost before anything reads it, so readers are never
// replaced and other mods can put their own around the same text.
public final class TextGuard {
	public static final int KEPT_SIZE = 200_000; // 1024 messages with a color for each of 100 letters have half of it
	public static final int MAX_DEBUG_LINE = 512;
	private static final int MAX_DEBUG_LINES = 256;
	private static final int MAX_DEBUG_LETTERS = 16384; // in all of them
	static final int LETTERS_PER_PART = 32; // they take about as much memory
	// of an item or a click. They never change, and names are measured every frame
	private static final Map<Object, Integer> DATA_SIZES = new MapMaker().weakKeys().makeMap();
	private static final int CHAT_PARTS = 10_000; // a full chat with a color for every letter has about 5000
	private static final int CHAT_LETTERS = 50_000; // the most one can have, unless the limit for one text is higher
	private static final int SHORT_CHAT = 400; // always shows whole, players can write 256 and there's a name before it
	private static final int SEARCH_LETTERS = 1000;

	// Whoever is reading an approved text right now. Only used on the client thread.
	private static @Nullable Object approved;
	private static Source source = Source.OTHER;
	private static @Nullable Component counted; // the last chat message

	// Which texture a letter is on only changes with this. What's counted with it is counted again then.
	public static int fontVersion;

	// Only what you can see gets an alert. Mods also read tooltips just to search them.
	public enum Source { OTHER, TOOLTIP, TITLE, CHAT, INDEX, TEXT_DISPLAY, NAME_TAG }

	private TextGuard() {}

	public static Source reading(Source next) {
		if (!CrashCushion.onClientThread()) return Source.OTHER;
		Source before = source;
		source = next;
		return before;
	}

	public static <T> T reading(Source next, Supplier<T> read) {
		Source before = reading(next);
		try {
			return read.get();
		} finally {
			reading(before);
		}
	}

	public static Source beginTooltip() {
		return reading(source == Source.TOOLTIP ? Source.TOOLTIP : Source.INDEX);
	}

	public static void hit(Alert alert, Why why) {
		if (!CrashCushion.onClientThread() || source == Source.INDEX) return;
		if (DrawPass.drawing() || source == Source.CHAT || source == Source.TITLE) alert.hit(why);
	}

	// Cuts text after max letters and adds three dots. What's left keeps its colors.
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

	// without cutting an emoji in half
	public static String head(String text, int end) {
		if (end < text.length() && end > 0 && Character.isHighSurrogate(text.charAt(end - 1))) end--;
		return text.substring(0, end);
	}

	// F3 has plain text with color codes in it. The list belongs to the game, so this makes a new one.
	public static List<String> debugLines(List<String> lines) {
		if (!Config.textGuard) return lines;
		List<String> kept = new ArrayList<>();
		boolean cut = false;
		int left = MAX_DEBUG_LETTERS;
		for (String line : lines) {
			if (kept.size() == MAX_DEBUG_LINES || left == 0) break;
			int most = Math.min(left, MAX_DEBUG_LINE);
			if (line != null && line.length() > most) {
				line = head(line, most);
				if (line.endsWith("\u00a7")) line = line.substring(0, line.length() - 1);
				line += "\u00a7r...";
				cut = true;
				left -= most;
			} else if (line != null) {
				left -= line.length();
			}
			kept.add(line);
		}
		if (!cut && kept.size() == lines.size()) return lines;
		hit(Alert.TEXT_CUT, Why.DEBUG_TEXT);
		return kept;
	}

	// stops counting once it's over max
	public static int length(Component text, int max) {
		if (text.getContents() instanceof PlainTextContents plain && text.getSiblings().isEmpty()
				&& plain.text().length() <= Config.textMaxLiteralCharacters) {
			return plain.text().length();
		}
		int simple = plainLength(text, max, 0);
		if (simple >= 0) return simple;
		int[] seen = {0};
		text.visit(run -> {
			seen[0] += run.length();
			return seen[0] > max ? FormattedText.STOP_ITERATION : Optional.empty();
		});
		return seen[0];
	}

	// Names are checked every frame, and nearly all of them are a few plain pieces. -1 if it isn't one.
	private static int plainLength(Component text, int max, int depth) {
		if (depth > 4 || text.getSiblings().size() > 16 || !(text.getContents() instanceof PlainTextContents plain)) return -1;
		int length = plain.text().length();
		if (length > max) return -1;
		for (Component sibling : text.getSiblings()) {
			int more = plainLength(sibling, max - length, depth + 1);
			if (more < 0) return -1;
			length += more;
		}
		return length;
	}

	public static @Nullable Component clipHud(@Nullable Component text) {
		return clipTo(text, Config.hudTextMaxLength, Source.OTHER);
	}

	public static @Nullable Component clipTitle(@Nullable Component text) {
		return clipTo(text, Config.hudTextMaxLength, Source.TITLE);
	}

	public static @Nullable Component clipTabHeader(@Nullable Component text) {
		return Config.textGuard ? clip(text, Config.tabHeaderMaxLength) : text;
	}

	public static MutableComponent clipScore(MutableComponent text) {
		return (MutableComponent) clipScoreboard(text);
	}

	// The game keeps the last 100 messages in memory whole, also what shows up when you point at them.
	public static Component chat(Component text) {
		if (!Config.textGuard) return text;
		if (text == counted) { // messages from the server come here twice
			counted = null;
			return text;
		}
		Source before = reading(Source.CHAT);
		try {
			if (partsLeft(text, CHAT_PARTS, 0) >= 0) return counted = limitLetters(text);
			return red(warning(TextCost.Result.PARTS));
		} finally {
			reading(before);
		}
	}

	private static Component limitLetters(Component text) {
		if (!Config.chatGuard) return text;
		int longest = Config.textLengthLimit ? Math.max(Config.textMaxLiteralCharacters, CHAT_LETTERS) : Integer.MAX_VALUE;
		int most = Math.clamp(ChatGuard.chatLettersLeft(), SHORT_CHAT, longest);
		int letters = length(text, most);
		if (letters > most) {
			Alert.CHAT.hit(Why.CHAT_LETTERS);
			return clip(text, SHORT_CHAT);
		}
		if (letters > SHORT_CHAT) ChatGuard.takeChatLetters(letters);
		return text;
	}

	// About how much memory it takes, one is about 60 bytes. Over KEPT_SIZE it stops counting.
	public static int size(Component text) {
		int left = partsLeft(text, KEPT_SIZE, 0);
		return left < 0 ? KEPT_SIZE + 1 : KEPT_SIZE - left;
	}

	// -1 if it has more. A server can send about 500 in each other, deeper ones would only run out of stack.
	static int partsLeft(Component text, int left, int depth) {
		if (left <= 0 || depth > 1000) return -1;
		left--;
		if (text.getContents() instanceof PlainTextContents plain) left -= plain.text().length() / LETTERS_PER_PART;
		left -= hiddenLetters(text.getStyle()) / LETTERS_PER_PART;
		left -= fontLetters(text.getStyle()) / LETTERS_PER_PART;
		if (left >= 0) {
			left = switch (text.getStyle().getHoverEvent()) {
				case HoverEvent.ShowText hover -> partsLeft(hover.value(), left, depth + 1);
				case HoverEvent.ShowItem hover -> partsLeft(hover.item(), left, depth + 1);
				case HoverEvent.ShowEntity hover when hover.entity().name.isPresent() -> partsLeft(hover.entity().name.get(), left, depth + 1);
				case null, default -> left;
			};
		}
		if (left >= 0 && text.getContents() instanceof ObjectContents picture && picture.fallback().isPresent()) left = partsLeft(picture.fallback().get(), left, depth + 1);
		if (left >= 0 && text.getContents() instanceof TranslatableContents translation) {
			left -= translation.getKey().length() / LETTERS_PER_PART;
			if (translation.getFallback() != null) left -= translation.getFallback().length() / LETTERS_PER_PART;
			for (Object argument : translation.getArgs()) {
				if (argument instanceof String plain) left -= plain.length() / LETTERS_PER_PART;
				if (left >= 0 && argument instanceof Component part) left = partsLeft(part, left, depth + 1);
			}
		}
		for (Component part : text.getSiblings()) {
			if (left < 0) break;
			left = partsLeft(part, left, depth + 1);
		}
		return left;
	}

	// what shift-clicking or clicking it uses
	private static int hiddenLetters(Style style) {
		int letters = style.getInsertion() == null ? 0 : style.getInsertion().length();
		return letters + switch (style.getClickEvent()) {
			case ClickEvent.CopyToClipboard click -> click.value().length();
			case ClickEvent.RunCommand click -> click.command().length();
			case ClickEvent.SuggestCommand click -> click.command().length();
			case ClickEvent.OpenUrl click -> click.uri().toString().length();
			case ClickEvent.Custom click -> letters(click.id())
				+ (click.payload().isPresent() ? DATA_SIZES.computeIfAbsent(click.payload().get(), tag -> ((Tag) tag).sizeInBytes()) : 0);
			case null, default -> 0;
		};
	}

	static int fontLetters(Style style) {
		return switch (style.getFont()) {
			case FontDescription.Resource font -> letters(font.id());
			case FontDescription.AtlasSprite picture -> letters(picture.atlasId()) + letters(picture.spriteId());
			default -> 0;
		};
	}

	private static int letters(Identifier id) {
		return id.getNamespace().length() + id.getPath().length();
	}

	static int partsLeft(DataComponentGetter item, int left, int depth) {
		CustomData data = item.get(DataComponents.CUSTOM_DATA);
		if (data != null) left -= DATA_SIZES.computeIfAbsent(data, unused -> data.copyTag().sizeInBytes()) / LETTERS_PER_PART;
		if (left < 0) return -1;
		Component name = item.get(DataComponents.CUSTOM_NAME), kind = item.get(DataComponents.ITEM_NAME);
		if (name != null) left = partsLeft(name, left, depth);
		if (left >= 0 && kind != null) left = partsLeft(kind, left, depth);
		for (Component line : item.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()) {
			if (left < 0) break;
			left = partsLeft(line, left, depth);
		}
		return left;
	}

	public static void fontsChanged() {
		fontVersion++;
		NameTagGuard.forgetNames();
	}

	public static @Nullable Component clipScoreboard(@Nullable Component text) {
		return clipName(text, Config.scoreboardMaxLength, Why.SCOREBOARD);
	}

	public static @Nullable Component clipTabName(@Nullable Component text) {
		return clipName(text, Config.tabNameMaxLength, Why.TAB_NAME);
	}

	// Long ranks are common, so it only says so if you asked for more alerts.
	private static @Nullable Component clipName(@Nullable Component text, int max, Why why) {
		if (!Config.nameLimits || !CrashCushion.onClientThread()) return text;
		Component clipped = clip(text, max);
		if (clipped != text && Config.verboseAlerts) hit(Alert.TEXT_CUT, why);
		return clipped;
	}

	static @Nullable Component clipTo(@Nullable Component text, int max, Source kind) {
		if (!Config.textGuard || text == null) return text;
		Source before = reading(kind);
		try {
			if (kind == Source.TITLE && Config.textGuardEverywhere) {
				Component safe = protect(text);
				if (safe != text) return safe;
			}
			Component clipped = clip(text, max);
			if (clipped != text) hit(Alert.TEXT_CUT, kind == Source.NAME_TAG ? Why.NAME_TAG : Why.HUD_TEXT);
			return clipped;
		} finally {
			reading(before);
		}
	}

	private static boolean on() {
		return Config.textGuard && CrashCushion.onClientThread();
	}

	// Read by TextCost instead of for real.
	public static boolean onlyMeasured(Component component) {
		return TextCost.partOfMeasured(component);
	}

	// Text read by the same reader as an approved text is part of it, and was already counted.
	public static boolean checksComponent(Object reader) {
		return Config.textGuardEverywhere && on() && reader != approved;
	}

	public static boolean checksTranslation(Object reader) {
		return on() && reader != approved;
	}

	// pictures made of text displays need far more letters than anything else
	static TextCost.Result tooLong(long letters) {
		boolean display = source == Source.TEXT_DISPLAY && CrashCushion.onClientThread();
		if (letters <= (display ? Config.textDisplayMaxCharacters : Config.textMaxLiteralCharacters)) return TextCost.Result.FINE;
		return display ? TextCost.Result.DISPLAY_LETTERS : TextCost.Result.LETTERS;
	}

	// Reads a text that was checked, without checking its parts again, or shows the warning instead.
	public static <T> Optional<T> read(@Nullable String warning, Object reader, Function<String, Optional<T>> show, Supplier<Optional<T>> read) {
		if (warning != null) return show.apply(warning);
		Object before = approved;
		approved = reader;
		try {
			return read.get();
		} finally {
			approved = before;
		}
	}

	// The searches of the recipe book and the creative inventory read items on other threads, where nothing else checks them.
	// A text that's too much isn't found, and of a long one only the start is.
	public static String searched(Component line) {
		try {
			return TextCost.of(line, false) == TextCost.Result.FINE ? line.getString(SEARCH_LETTERS) : "";
		} catch (RuntimeException e) {
			return ""; // one of another mod can fail
		}
	}

	// null if it's fine to read
	public static @Nullable Why whyNot(Component component) {
		return on() ? TextCost.of(component, false).why : null;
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
		return warning == null ? component : red(warning);
	}

	private static @Nullable String warning(TextCost.Result result) {
		if (result == TextCost.Result.FINE) return null;
		hit(Alert.TEXT, result.why);
		return result.translation
			? Language.getInstance().getOrDefault("crashcushion.translation", "Translation crash blocked")
			: tooLong();
	}

	private static String tooLong() {
		return Language.getInstance().getOrDefault("crashcushion.alert.TEXT", "Long text blocked");
	}

	private static Component red(String warning) {
		return Component.literal(warning).withStyle(ChatFormatting.RED);
	}

	static Component blocked() {
		return red(tooLong());
	}
}
