package com.crashcushion.guard;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.crashcushion.CrashCushion;
import com.google.common.collect.MapMaker;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.ObjectContents;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.StringDecomposer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.ItemLore;
import org.jspecify.annotations.Nullable;

// Decides whether the client may read a text at all, and shortens text that is drawn in full every
// frame. The size of a text is worked out by TextCost before anything reads it, so readers are never
// replaced and other mods can put their own around the same text.
public final class TextGuard {
	// Whoever is reading an approved text right now. Only used on the client thread.
	private static @Nullable Object approved;

	private TextGuard() {}

	// Only what you can see gets an alert. Mods also read tooltips just to search them.
	public enum Source { OTHER, TOOLTIP, TITLE, CHAT, INDEX }

	private static Source source = Source.OTHER;

	public static Source reading(Source next) {
		if (!CrashCushion.onClientThread()) return Source.OTHER;
		Source before = source;
		source = next;
		return before;
	}

	public static Source beginTooltip() {
		return reading(source == Source.TOOLTIP ? Source.TOOLTIP : Source.INDEX);
	}

	public static void hit(Alert alert) {
		if (!CrashCushion.onClientThread() || source == Source.INDEX) return;
		if (DrawPass.drawing() || source == Source.CHAT || source == Source.TITLE) alert.hit();
	}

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
	public static String head(String text, int end) {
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
		hit(Alert.TEXT_CUT);
		return (edited == null ? lines : edited).subList(0, keep);
	}

	// Character count, abandoned as soon as it passes max. A lone plain literal is answered directly.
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
		return Config.textGuard ? clip(text, Math.min(Config.tabHeaderMaxLength, Config.hudTextMaxLength)) : text;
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
			return Component.literal(warning(TextCost.Result.TOO_LONG)).withStyle(ChatFormatting.RED);
		} finally {
			reading(before);
		}
	}

	private static @Nullable Component counted;

	private static Component limitLetters(Component text) {
		int most = Math.clamp(PacketGuard.chatLettersLeft(), SHORT_CHAT, CHAT_LETTERS);
		int letters = length(text, most);
		if (letters > most) {
			Alert.CHAT.hit();
			return clip(text, SHORT_CHAT);
		}
		if (letters > SHORT_CHAT) PacketGuard.takeChatLetters(letters);
		return text;
	}

	public static final int KEPT_SIZE = 200_000; // 1024 messages with a color for each of 100 letters have half of it

	// About how much memory it takes, one is about 60 bytes. Over KEPT_SIZE it stops counting.
	public static int size(Component text) {
		int left = partsLeft(text, KEPT_SIZE, 0);
		return left < 0 ? KEPT_SIZE + 1 : KEPT_SIZE - left;
	}

	// -1 if it has more. A server can send about 500 in each other, deeper ones would only run out of stack.
	private static int partsLeft(Component text, int left, int depth) {
		if (left <= 0 || depth > 1000) return -1;
		left--;
		if (text.getContents() instanceof PlainTextContents plain) left -= plain.text().length() / LETTERS_PER_PART;
		if (left >= 0 && text.getStyle().getHoverEvent() instanceof HoverEvent.ShowText hover) left = partsLeft(hover.value(), left, depth + 1);
		if (left >= 0 && text.getStyle().getHoverEvent() instanceof HoverEvent.ShowEntity hover && hover.entity().name.isPresent()) left = partsLeft(hover.entity().name.get(), left, depth + 1);
		if (left >= 0 && text.getStyle().getHoverEvent() instanceof HoverEvent.ShowItem hover) left = partsLeft(hover.item(), left, depth + 1);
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

	private static int partsLeft(DataComponentGetter item, int left, int depth) {
		Component name = item.get(DataComponents.CUSTOM_NAME), kind = item.get(DataComponents.ITEM_NAME);
		if (name != null) left = partsLeft(name, left, depth);
		if (left >= 0 && kind != null) left = partsLeft(kind, left, depth);
		for (Component line : item.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines()) {
			if (left < 0) break;
			left = partsLeft(line, left, depth);
		}
		return left;
	}

	// ------------------------------------------------------------------ all name tags together

	private static final int LETTERS_PER_PART = 32; // they take about as much memory
	private static final int CHAT_PARTS = 10_000; // a full chat with a color for every letter has about 5000
	private static final int CHAT_LETTERS = 50_000; // the most one can have
	private static final int SHORT_CHAT = 400; // always shows whole, players can write 256 and there's a name before it
	private static final int NAME_PARTS = 2000; // a name of 1000 letters with a color each has 1001
	private static final int MAP_NAME_LETTERS = 100;
	private static final int NAME_QUADS = 200_000; // over a thousand names with colors, shadows and icons
	private static final NearestBudget NAMES = new NearestBudget();
	private static final NearestBudget PLAYER_NAMES = new NearestBudget(); // on their own, so other names can't hide them

	public static void newFrame() {
		NAMES.newFrame(NAME_QUADS);
		PLAYER_NAMES.newFrame(NAME_QUADS);
		newPass();
	}

	public static void newPass() {
		NAMES.newPass();
		PLAYER_NAMES.newPass();
	}

	public static @Nullable Component clipNameTag(@Nullable Component text) {
		return clipTo(text, Config.nameTagMaxLength, Source.OTHER);
	}

	// Empty parts aren't letters, so nothing else counts them, and the game copies the name twice a frame.
	public static @Nullable Component tooManyParts(@Nullable Component name) {
		if (!Config.textGuard || name == null) return null;
		int max = Math.max(NAME_PARTS, Config.nameTagMaxLength);
		return NAME_SIZES.computeIfAbsent(name, TextGuard::size) > max ? blocked() : null;
	}

	// an entity keeps the same object until its name changes
	private static final Map<Component, Integer> NAME_SIZES = new MapMaker().weakKeys().makeMap();

	// The game looks for the names that turn a mob upside down or into a rainbow every frame, and writes the whole name out for it.
	public static @Nullable Component secretName(@Nullable Component name) {
		return tooManyParts(name) == null ? name : null;
	}

	// Drawn on every copy of the map, and an anvil allows 50 letters.
	public static Component mapName(Component name) {
		return Config.textGuard && partsLeft(name, MAP_NAME_LETTERS * 2, 0) < 0 ? blocked() : clip(name, MAP_NAME_LETTERS);
	}

	public static @Nullable Component nameTag(@Nullable Component name, Entity entity) {
		Component text = clipNameTag(name);
		if (text == null || !Config.textGuard) return text;
		int quads = quads(text);
		double distance = Minecraft.getInstance().getEntityRenderDispatcher().distanceToSqr(entity);
		if ((entity instanceof Player ? PLAYER_NAMES : NAMES).drawStrict(distance, quads)) return text;
		Alert.NAMES.hit();
		return null;
	}

	// Bold letters are drawn twice, lines go over each letter, and a shadow is all of it again.
	// Pictures can be left out of the length, so those count as the most a letter can be.
	static int quads(Component name) {
		int most = Config.nameTagMaxLength * 8 + 8;
		int[] quads = {0};
		boolean[] textures = {false};
		name.visit((style, run) -> {
			textures[0] |= !style.getFont().equals(FontDescription.DEFAULT) || hasBigLetters(run);
			if (!(style.getFont() instanceof FontDescription.Resource)) {
				quads[0] += 8;
			} else if (run.indexOf(ChatFormatting.PREFIX_CODE) < 0) {
				quads[0] += quads(style) * run.length();
			} else {
				StringDecomposer.iterateFormatted(run, style, (at, now, letter) -> {
					quads[0] += quads(now);
					return true;
				});
			}
			return quads[0] > most ? FormattedText.STOP_ITERATION : Optional.empty();
		}, Style.EMPTY);
		if (quads[0] > most) return Integer.MAX_VALUE;
		return textures[0] ? quads[0] + textureChanges(name) : quads[0];
	}

	// Which texture a letter is on only changes with this. What's counted with it is counted again then.
	public static int fontVersion;

	public static void fontsChanged() {
		fontVersion++;
		forgetNames();
	}

	public static void forgetNames() {
		CHANGES.clear();
		changesSize = 0;
	}

	// Names are asked for every frame and made new each time, and this takes ten times as long as the rest.
	private static final Map<Component, Integer> CHANGES = new HashMap<>();
	private static int changesSize; // a name can have thousands of parts, and a command can change it every tick

	private static int textureChanges(Component name) {
		Integer known = CHANGES.get(name);
		if (known != null) return known;
		int size = size(name);
		if (CHANGES.size() >= 4096 || changesSize + size > KEPT_SIZE) forgetNames();
		changesSize += size;
		int changes = TextDisplayGuard.textureChanges(name.getVisualOrderText(), new Object[1]);
		CHANGES.put(name, changes);
		return changes;
	}

	private static boolean hasBigLetters(String run) {
		for (int i = 0; i < run.length(); i++) if (run.charAt(i) > 0xFF) return true;
		return false;
	}

	private static int quads(Style style) {
		int quads = (style.isBold() ? 2 : 1) + (style.isUnderlined() ? 1 : 0) + (style.isStrikethrough() ? 1 : 0);
		return style.getShadowColor() == null ? quads : quads * 2;
	}

	public static @Nullable Component clipScoreboard(@Nullable Component text) {
		return Config.nameLimits && CrashCushion.onClientThread() ? clip(text, Config.scoreboardMaxLength) : text;
	}

	public static @Nullable Component clipTabName(@Nullable Component text) {
		return Config.nameLimits && CrashCushion.onClientThread() ? clip(text, Config.tabNameMaxLength) : text;
	}

	private static @Nullable Component clipTo(@Nullable Component text, int max, Source kind) {
		if (!Config.textGuard || text == null) return text;
		Source before = reading(kind);
		try {
			if (kind == Source.TITLE && Config.textGuardEverywhere) {
				Component safe = protect(text);
				if (safe != text) return safe;
			}
			Component clipped = clip(text, max);
			if (clipped != text) hit(Alert.TEXT_CUT);
			return clipped;
		} finally {
			reading(before);
		}
	}

	// ------------------------------------------------------------------ measuring before a read

	private static boolean on() {
		return Config.textGuard && CrashCushion.onClientThread();
	}

	// Text read by the same reader as an approved text is part of it, and was already counted.
	// Read by TextCost instead of for real.
	public static boolean onlyMeasured(Component component) {
		return TextCost.partOfMeasured(component);
	}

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

	private static final int SEARCH_LETTERS = 1000;

	// The searches of the recipe book and the creative inventory read items on other threads, where nothing else checks them.
	// A text that's too much isn't found, and of a long one only the start is.
	public static String searched(Component line) {
		try {
			return TextCost.of(line, false) == TextCost.Result.FINE ? line.getString(SEARCH_LETTERS) : "";
		} catch (RuntimeException e) {
			return ""; // a broken translation
		}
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
		hit(Alert.TEXT);
		return result == TextCost.Result.BAD_TRANSLATION
			? Language.getInstance().getOrDefault("crashcushion.translation", "Translation crash blocked")
			: Language.getInstance().getOrDefault("crashcushion.alert.TEXT", "Long text blocked");
	}

	private static Component blocked() {
		return Component.literal(Language.getInstance().getOrDefault("crashcushion.alert.TEXT", "Long text blocked")).withStyle(ChatFormatting.RED);
	}
}
