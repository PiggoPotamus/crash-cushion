package com.crashcushion.guard.text;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.NearestBudget;
import com.google.common.collect.MapMaker;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.StringDecomposer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

// Name tags: how long each can be, and how much all of them together can draw in a frame.
public final class NameTagGuard {
	private static final int NAME_PARTS = 2000; // a name of 1000 letters with a color each has 1001
	private static final int MAP_NAME_LETTERS = 100;
	private static final int NAME_QUADS = 200_000; // over a thousand names with colors, shadows and icons
	private static final NearestBudget NAMES = new NearestBudget();
	private static final NearestBudget PLAYER_NAMES = new NearestBudget(); // on their own, so other names can't hide them

	// an entity keeps the same object until its name changes
	private static final Map<Component, Integer> NAME_SIZES = new MapMaker().weakKeys().makeMap();

	// Names are asked for every frame and made new each time, and this takes ten times as long as the rest.
	// Only for short ones, as finding a name here compares every part of it. Without what can't be seen, like the
	// item you get when you point at a name in chat.
	private static final Map<List<Object>, Integer> CHANGES = new HashMap<>();
	private static final int CHANGES_MAX_NAMES = 4096;
	private static final int CHANGES_MAX_PARTS = 128; // the name is in there twice, like in nameTag
	private static int changesSize; // a name can have thousands of parts, and a command can change it every tick

	private NameTagGuard() {}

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
		return TextGuard.clipTo(text, Config.nameTagMaxLength, TextGuard.Source.NAME_TAG);
	}

	// Empty parts aren't letters, so nothing else counts them, and the game copies the name twice a frame.
	public static @Nullable Component tooManyParts(@Nullable Component name) {
		if (!Config.textGuard || name == null) return null;
		int max = Math.max(NAME_PARTS, Config.nameTagMaxLength);
		return NAME_SIZES.computeIfAbsent(name, text -> Math.max(TextGuard.size(text), TextCost.pieces(text))) > max ? TextGuard.blocked() : null;
	}

	// The name itself says it already.
	public static void partsAlert() {
		if (Config.verboseAlerts) TextGuard.hit(Alert.TEXT, Why.TEXT_PARTS);
	}

	// The game looks for the names that turn a mob upside down or into a rainbow every frame, and writes the whole name out for it.
	public static @Nullable Component secretName(@Nullable Component name) {
		return tooManyParts(name) == null ? name : null;
	}

	// Drawn on every copy of the map, and an anvil allows 50 letters.
	public static Component mapName(Component name) {
		return Config.textGuard && TextGuard.partsLeft(name, MAP_NAME_LETTERS * 2, 0) < 0 ? TextGuard.blocked() : TextGuard.clip(name, MAP_NAME_LETTERS);
	}

	public static @Nullable Component nameTag(@Nullable Component name, Entity entity) {
		if (name == null || !Config.textGuard) return name;
		// with the team's prefix and suffix. The name is in there twice, also in what shows up when you point at it
		int most = (int) Math.min(2L * Math.max(NAME_PARTS, Config.nameTagMaxLength) + 100, Integer.MAX_VALUE);
		int left = TextGuard.partsLeft(name, most, 0);
		int parts = Math.max(most - left, TextCost.pieces(name)); // a translation can repeat them
		if (left < 0 || parts > most) {
			partsAlert();
			name = TextGuard.blocked();
			parts = 0;
		}
		Component text = clipNameTag(name);
		int quads = Math.max(quads(text), parts / 2); // empty parts take time too
		double distance = Minecraft.getInstance().getEntityRenderDispatcher().distanceToSqr(entity);
		if ((entity instanceof Player ? PLAYER_NAMES : NAMES).drawStrict(distance, quads)) return text;
		Alert.NAMES.hit(Why.ALL_NAME_TAGS);
		return null;
	}

	// Bold letters are drawn twice, lines go over each letter, and a shadow is all of it again.
	// Pictures can be left out of the length, so those count as the most a letter can be.
	static int quads(Component name) {
		long most = Math.min(Config.nameTagMaxLength * 8L + 8, Integer.MAX_VALUE / 2);
		long[] quads = {0};
		boolean[] textures = {false};
		name.visit((style, run) -> {
			textures[0] |= !style.getFont().equals(FontDescription.DEFAULT) || hasBigLetters(run);
			if (!(style.getFont() instanceof FontDescription.Resource)) {
				quads[0] += 8;
			} else if (run.indexOf(ChatFormatting.PREFIX_CODE) < 0) {
				quads[0] += (long) quads(style) * run.length();
			} else {
				StringDecomposer.iterateFormatted(run, style, (at, now, letter) -> {
					quads[0] += quads(now);
					return true;
				});
			}
			return quads[0] > most ? FormattedText.STOP_ITERATION : Optional.empty();
		}, Style.EMPTY);
		if (quads[0] > most) return Integer.MAX_VALUE;
		return (int) quads[0] + (textures[0] ? textureChanges(name) : 0);
	}

	public static void forgetNames() {
		NAME_SIZES.clear(); // another language can make them longer
		CHANGES.clear();
		changesSize = 0;
	}

	private static int textureChanges(Component name) {
		List<Object> drawn = new ArrayList<>();
		int[] size = {0};
		name.visit((style, run) -> {
			drawn.add(style.getFont());
			drawn.add(run);
			size[0] += 1 + (run.length() + TextGuard.fontLetters(style)) / TextGuard.LETTERS_PER_PART;
			return size[0] > CHANGES_MAX_PARTS ? FormattedText.STOP_ITERATION : Optional.empty();
		}, Style.EMPTY);
		if (size[0] > CHANGES_MAX_PARTS) return Math.max(size[0], name.getString().length()) * TextDisplayGuard.TEXTURE_CHANGE; // the most it can be
		Integer known = CHANGES.get(drawn);
		if (known != null) return known;
		if (CHANGES.size() >= CHANGES_MAX_NAMES || changesSize + size[0] > TextGuard.KEPT_SIZE) forgetNames();
		changesSize += size[0];
		int changes = TextDisplayGuard.textureChanges(name.getVisualOrderText(), new Object[1]);
		CHANGES.put(drawn, changes);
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
}
