package com.crashcushion.config;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// @Entry fields are shared by the settings screen and the properties file.
public class Config {
	// not the one from CrashCushion, that would load game classes
	private static final Logger LOGGER = LoggerFactory.getLogger("crashcushion");

	@Retention(RetentionPolicy.RUNTIME)
	@Target(ElementType.FIELD)
	public @interface Entry {
		String category();
		String label();
		double min() default 0;
		double max() default Integer.MAX_VALUE;
		boolean advanced() default false; // hidden until the screen's Advanced button is on
		String needs() default ""; // the switch that has to be on, or this does nothing
		String[] words() default {}; // more words to find it with, crashcushion.words.* in the language files
	}

	public enum HudPosition {
		TOP_LEFT, TOP, TOP_RIGHT, RIGHT,
		BOTTOM_RIGHT, BOTTOM, BOTTOM_LEFT, LEFT;

		public HudPosition next() {
			return values()[(ordinal() + 1) % values().length];
		}
	}

	// General
	@Entry(category = "General", label = "Show alerts when something is limited")
	public static boolean hudStatus = true;
	@Entry(category = "General", label = "Alert position", needs = "hudStatus")
	public static HudPosition hudPosition = HudPosition.TOP_LEFT;
	@Entry(category = "General", label = "Alert size in percent", min = 50, max = 300, needs = "hudStatus")
	public static int hudSize = 100;
	@Entry(category = "General", label = "Verbose alerts")
	public static boolean verboseAlerts = false;

	// Chat and HUD
	@Entry(category = "Chat", label = "Allow server dialogs", words = {"MENU"})
	public static boolean allowDialogs = true;
	@Entry(category = "Chat", label = "Show our buttons in dialogs", needs = "allowDialogs", words = {"MENU"})
	public static boolean dialogButtons = true;
	@Entry(category = "Chat", label = "Block dangerous dialogs", needs = "allowDialogs", words = {"MENU", "CRASH"})
	public static boolean dialogGuard = true;
	@Entry(category = "Chat", label = "Max dialog text characters", min = 256, needs = "dialogGuard", words = {"MENU"})
	public static int dialogMaxCharacters = 30000;
	@Entry(category = "Chat", label = "Max dialog opens per second", min = 1, advanced = true, needs = "dialogGuard", words = {"MENU"})
	public static int dialogMaxPerSecond = 4;
	@Entry(category = "Chat", label = "Limit server messages", words = {"LAG"})
	public static volatile boolean chatGuard = true;
	@Entry(category = "Chat", label = "Max messages at once", min = 1, advanced = true, needs = "chatGuard")
	public static volatile int chatBurst = 300;
	@Entry(category = "Chat", label = "Max messages per second", min = 1, advanced = true, needs = "chatGuard")
	public static volatile int chatMaxPerSecond = 200;
	@Entry(category = "Chat", label = "Limit advancement and recipe popups", words = {"LAG"})
	public static boolean toastGuard = true;
	@Entry(category = "Chat", label = "Max waiting popups", min = 0, advanced = true, needs = "toastGuard")
	public static int maxQueuedToasts = 250;
	@Entry(category = "Chat", label = "Limit scoreboard and tab text")
	public static boolean nameLimits = true;
	@Entry(category = "Chat", label = "Max characters per scoreboard entry", min = 8, max = 100000, advanced = true, needs = "nameLimits")
	public static int scoreboardMaxLength = 250;
	@Entry(category = "Chat", label = "Max characters per tab name", min = 8, max = 100000, advanced = true, needs = "nameLimits")
	public static int tabNameMaxLength = 250;
	@Entry(category = "Chat", label = "Max tab header/footer characters", min = 64, max = 16384, advanced = true, needs = "textGuard")
	public static int tabHeaderMaxLength = 4000;
	@Entry(category = "Chat", label = "Max HUD text characters", min = 64, needs = "textGuard")
	public static int hudTextMaxLength = 4000;

	// Text
	@Entry(category = "Text", label = "Block text that crashes the game", words = {"CRASH"})
	public static boolean textGuard = true;
	@Entry(category = "Text", label = "Also check normal text", advanced = true, needs = "textGuard")
	public static boolean textGuardEverywhere = true;
	@Entry(category = "Text", label = "Limit text length", needs = "textGuard")
	public static boolean textLengthLimit = true;
	@Entry(category = "Text", label = "Max characters in one text", min = 256, needs = "textLengthLimit")
	public static int textMaxLiteralCharacters = 50000;
	@Entry(category = "Text", label = "Max characters in one text display", min = 256, needs = "textLengthLimit", words = {"IMAGE"})
	public static int textDisplayMaxCharacters = 50000;
	@Entry(category = "Text", label = "Max name tag characters", min = 64, needs = "textGuard", words = {"NAMETAG"})
	public static int nameTagMaxLength = 1000;
	@Entry(category = "Text", label = "Max repeated and obfuscated characters", min = 256, advanced = true, needs = "textLengthLimit", words = {"OBFUSCATED"})
	public static int textMaxCharacters = 100000;
	@Entry(category = "Text", label = "Obfuscated letter cost in one text", min = 1, max = 1000, advanced = true, words = {"OBFUSCATED"})
	public static int textObfuscatedWeight = 50;
	@Entry(category = "Text", label = "Variety of obfuscated letters", min = 0, max = 256, advanced = true, needs = "textGuard", words = {"OBFUSCATED"})
	public static int obfuscatedGlyphPool = 8;
	@Entry(category = "Text", label = "Max translations inside each other", min = 1, max = 150, advanced = true, needs = "textGuard")
	public static int textMaxTranslationDepth = 24;
	@Entry(category = "Text", label = "Max translations per text", min = 1, advanced = true, needs = "textGuard")
	public static int textMaxTranslationVisits = 3000;
	@Entry(category = "Text", label = "Limit text displays", words = {"LAG", "HIDDEN"})
	public static boolean textDisplayGuard = true;
	@Entry(category = "Text", label = "Max characters in all text displays", min = 1024, needs = "textDisplayGuard", words = {"HIDDEN", "IMAGE"})
	public static int textDisplayLettersPerFrame = 250000;
	@Entry(category = "Text", label = "Max new text display letters per frame", min = 1024, advanced = true, needs = "textDisplayGuard")
	public static int textDisplayLayoutPerFrame = 250000;
	@Entry(category = "Text", label = "Obfuscated letter cost in displays", min = 1, max = 1000, advanced = true, needs = "textDisplayGuard", words = {"OBFUSCATED"})
	public static int textDisplayObfuscatedCost = 6;
	@Entry(category = "Text", label = "Optimise text displays", words = {"LAG", "FAST", "IMAGE"})
	public static boolean optimiseTextDisplays = true;

	// Items
	@Entry(category = "Items", label = "Item fixes", words = {"CRASH"})
	public static boolean itemFixes = true;
	@Entry(category = "Items", label = "Warn about broken bundles", words = {"CRASH"})
	public static boolean bundleWarning = true;
	@Entry(category = "Items", label = "Max characters per tooltip line", min = 64, needs = "textGuard")
	public static int tooltipLineMaxLength = 4000;
	@Entry(category = "Items", label = "Max total tooltip characters", min = 256, needs = "textGuard")
	public static int tooltipMaxLength = 130000;
	@Entry(category = "Items", label = "Limit maps", words = {"LAG"})
	public static boolean mapGuard = true;
	@Entry(category = "Items", label = "Max loaded maps", min = 64, advanced = true, needs = "mapGuard", words = {"HIDDEN"})
	public static int mapMaxStored = 8192;
	@Entry(category = "Items", label = "Max new maps per second", min = 1, advanced = true, needs = "mapGuard")
	public static int mapMaxNewPerSecond = 500;
	@Entry(category = "Items", label = "Max icons per map", min = 0, advanced = true, needs = "mapGuard")
	public static int mapMaxIcons = 300;

	// Entities
	@Entry(category = "Entities", label = "Limit entities", words = {"LAG", "HIDDEN"})
	public static boolean entityGuard = true;
	@Entry(category = "Entities", label = "Show boxes for missing entities", needs = "entityGuard", words = {"HIDDEN"})
	public static boolean entityHighlight = true;
	@Entry(category = "Entities", label = "Max entity draw points per frame", min = 100, needs = "entityGuard", words = {"LAG", "HIDDEN", "ARMOR"})
	public static int entityDrawPoints = 6144;
	@Entry(category = "Entities", label = "Max players shown", min = 0, max = 10000, words = {"LAG", "HIDDEN"})
	public static int maxPlayersDrawn = 200;
	@Entry(category = "Entities", label = "Limit entity shadows", words = {"LAG"})
	public static boolean shadowGuard = true;
	@Entry(category = "Entities", label = "Limit dragon death animation", advanced = true, words = {"CRASH"})
	public static boolean dragonFix = true;
	@Entry(category = "Entities", label = "Max entity points at once", min = 10, advanced = true, needs = "entityGuard")
	public static double entityBurst = 4000;
	@Entry(category = "Entities", label = "Max entity points per second", min = 1, advanced = true, needs = "entityGuard", words = {"LAG"})
	public static double entityRefillPerSecond = 2000;
	@Entry(category = "Entities", label = "Max loaded entity points", min = 100, advanced = true, needs = "entityGuard", words = {"HIDDEN"})
	public static double entityMaxLoaded = 20000;
	@Entry(category = "Entities", label = "Max players loaded", min = 1, max = 10000, advanced = true, words = {"HIDDEN", "CRASH"})
	public static int maxPlayersLoaded = 1000;
	@Entry(category = "Entities", label = "Max waiting entities", min = 0, advanced = true, needs = "entityGuard", words = {"HIDDEN"})
	public static int entityMaxQueued = 100000;
	@Entry(category = "Entities", label = "Max waiting time in seconds", min = 1, max = 3600, advanced = true, needs = "entityGuard", words = {"HIDDEN"})
	public static int entityMaxWaitSeconds = 60;
	@Entry(category = "Entities", label = "Pause new entities below FPS", min = 0, max = 240, advanced = true, needs = "entityGuard", words = {"LAG"})
	public static int entityPauseBelowFps = 15;
	@Entry(category = "Entities", label = "Points per display or marker", min = 0, max = 1000, advanced = true, needs = "entityGuard")
	public static double costDisplay = 0.25;
	@Entry(category = "Entities", label = "Points per dropped item or projectile", min = 0, max = 1000, advanced = true, needs = "entityGuard")
	public static double costMisc = 1;
	@Entry(category = "Entities", label = "Points per mob", min = 0, max = 1000, advanced = true, needs = "entityGuard")
	public static double costMob = 2;
	@Entry(category = "Entities", label = "Points per large mob", min = 0, max = 1000, advanced = true, needs = "entityGuard")
	public static double costLarge = 8;
	@Entry(category = "Entities", label = "Points per boss", min = 0, max = 10000, advanced = true, needs = "entityGuard")
	public static double costBoss = 100;
	@Entry(category = "Entities", label = "Max lightning bolts per frame", min = 0, max = 16000, advanced = true, words = {"HIDDEN"})
	public static int lightningPerFrame = 2000;
	@Entry(category = "Entities", label = "Max shadow checks per frame", min = 0, advanced = true, needs = "shadowGuard", words = {"HIDDEN"})
	public static int shadowBlocksPerFrame = 65000;

	// Blocks
	@Entry(category = "Blocks", label = "Limit block entities", words = {"LAG", "HIDDEN"})
	public static boolean blockEntityGuard = true;
	@Entry(category = "Blocks", label = "Max loaded block entities", min = 256, needs = "blockEntityGuard", words = {"HIDDEN"})
	public static int blockEntityMaxTotal = 8000;
	@Entry(category = "Blocks", label = "Max block draw points per frame", min = 64, needs = "blockEntityGuard", words = {"LAG", "HIDDEN"})
	public static int blockEntityRenderBudget = 8192;
	@Entry(category = "Blocks", label = "Limit banner patterns", words = {"LAG"})
	public static boolean bannerGuard = true;
	@Entry(category = "Blocks", label = "Max simple block entities", min = 1, advanced = true, needs = "blockEntityGuard")
	public static int blockEntityMaxLightweight = 65000;
	@Entry(category = "Blocks", label = "Max block entity updates per tick", min = 1, advanced = true, needs = "blockEntityGuard")
	public static int blockEntityUpdatesPerTick = 500;
	@Entry(category = "Blocks", label = "Max sign texts per frame", min = 0, advanced = true, needs = "blockEntityGuard", words = {"HIDDEN"})
	public static int signTextsPerFrame = 1024;
	@Entry(category = "Blocks", label = "Max pattern layers per frame", min = 0, advanced = true, needs = "bannerGuard", words = {"HIDDEN"})
	public static int bannerLayersPerFrame = 4096;

	// Particles
	@Entry(category = "Particles", label = "Limit particles", words = {"LAG"})
	public static volatile boolean particles = true;
	@Entry(category = "Particles", label = "Max server particles per second", min = 1, advanced = true, needs = "particles", words = {"HIDDEN"})
	public static int particleMaxPerWindow = 32768;
	@Entry(category = "Particles", label = "Max particles in one effect", min = 1, advanced = true, needs = "particles", words = {"HIDDEN"})
	public static int particleMaxPerPacket = 4096;
	@Entry(category = "Particles", label = "Max server particle effects per second", min = 1, max = 1000000, advanced = true, needs = "particles")
	public static volatile int particlePacketsPerSecond = 30000;
	@Entry(category = "Particles", label = "Max normal game particles per second", min = 100, advanced = true, needs = "particles")
	public static int particleLocalPerSecond = 40000;
	@Entry(category = "Particles", label = "Max block effects per tick", min = 1, advanced = true, needs = "particles")
	public static int levelEventsPerTick = 500;

	// Sounds
	@Entry(category = "Sounds", label = "Limit /stopsound spam")
	public static boolean stopSoundFix = true;
	@Entry(category = "Sounds", label = "Limit sound spam", words = {"LAG"})
	public static boolean soundSpamFix = true;
	@Entry(category = "Sounds", label = "Max /stopsound calls per tick", min = 1, max = 10000, advanced = true, needs = "stopSoundFix")
	public static int stopSoundMaxPerTick = 500;
	@Entry(category = "Sounds", label = "Max starts of one long sound per tick", min = 1, max = 10000, advanced = true, needs = "soundSpamFix")
	public static int soundMaxSamePerTick = 30;
	@Entry(category = "Sounds", label = "Max long sound starts per second", min = 1, max = 10000, advanced = true, needs = "soundSpamFix")
	public static int soundMaxStreamingPerSecond = 250;

	// Fixes
	@Entry(category = "Fixes", label = "Vanilla crash fixes", words = {"CRASH"})
	public static boolean vanillaCrashFixes = true;
	@Entry(category = "Fixes", label = "Resource pack fixes", words = {"CRASH", "PACK"})
	public static boolean packFixes = true;
	@Entry(category = "Fixes", label = "Recipe fixes", advanced = true, words = {"CRASH"})
	public static boolean recipeFixes = true;
	@Entry(category = "Fixes", label = "Invalid teleport fix", advanced = true, words = {"CRASH"})
	public static boolean teleportGuard = true;
	@Entry(category = "Fixes", label = "Chunk ban fix", words = {"KICK"})
	public static boolean chunkBanFix = true;
	@Entry(category = "Fixes", label = "Oversized item kick fix", words = {"KICK"})
	public static boolean creativeKickFix = true;
	@Entry(category = "Fixes", label = "Block impossible explosions", advanced = true, words = {"CRASH"})
	public static boolean explosionGuard = true;
	@Entry(category = "Fixes", label = "Ignore impossible turns", advanced = true, words = {"CRASH"})
	public static boolean rotationFix = true;
	@Entry(category = "Fixes", label = "Max turn by the server in degrees", min = 360, max = 1000000, advanced = true, needs = "rotationFix")
	public static int rotationMax = 360_000;

	// Connection
	@Entry(category = "Connection", label = "Hold Esc to disconnect", words = {"KICK"})
	public static boolean holdEscToLeave = true;
	@Entry(category = "Connection", label = "Ignore server resource packs", words = {"PACK"})
	public static volatile boolean skipServerPacks = false;
	@Entry(category = "Connection", label = "Disconnect when FPS stays very low", words = {"LAG", "KICK"})
	public static boolean lowFpsDisconnect = true;
	@Entry(category = "Connection", label = "Disconnect on freezes", words = {"KICK", "CRASH"})
	public static volatile boolean freezeDisconnect = true;
	@Entry(category = "Connection", label = "Freeze seconds before disconnecting", min = 0, max = 3600, needs = "freezeDisconnect", words = {"KICK", "CRASH"})
	public static volatile int freezeWatchdogSeconds = 4;
	@Entry(category = "Connection", label = "Recover from freezes and crashes", words = {"KICK", "CRASH"})
	public static volatile boolean recoverRendering = true;
	@Entry(category = "Connection", label = "Freeze seconds before recovering", min = 1, max = 3600, advanced = true, needs = "recoverRendering", words = {"CRASH"})
	public static volatile int recoverSeconds = 2;
	@Entry(category = "Connection", label = "Freeze seconds while joining", min = 0, max = 3600, advanced = true, needs = "freezeDisconnect", words = {"KICK", "CRASH"})
	public static volatile int joiningFreezeSeconds = 30;
	@Entry(category = "Connection", label = "Slow frame time in ms", min = 50, max = 600000, advanced = true, needs = "lowFpsDisconnect", words = {"LAG"})
	public static int lowFpsFrameMs = 500;
	@Entry(category = "Connection", label = "Slow frames before disconnecting", min = 2, max = 100000, advanced = true, needs = "lowFpsDisconnect", words = {"LAG", "KICK"})
	public static int lowFpsFrames = 20;

	public static final Map<String, String> DEFAULTS = new HashMap<>();
	private static final List<Field> ENTRIES = findEntries();

	public static int version; // goes up when settings were changed

	// The same, but only for these. Text that was already checked has to be checked again then.
	public static int textVersion;
	static final Set<String> TEXT_CHECKS = Set.of("textGuard", "textGuardEverywhere", "textLengthLimit", "textMaxLiteralCharacters",
		"textDisplayMaxCharacters", "textMaxCharacters", "textObfuscatedWeight", "textMaxTranslationDepth", "textMaxTranslationVisits");

	private static final String FORMAT_KEY = "configFormat";
	// What this version doesn't know, from a newer one. It stays in the file for when you update again.
	private static final Properties UNKNOWN = new Properties();
	private static int format = ConfigUpgrade.CURRENT;

	static {
		for (Field field : entries()) {
			DEFAULTS.put(field.getName(), get(field));
		}
	}

	public enum Preset {
		LIGHT(1.5),
		NORMAL(1),
		STRICT(0.5);

		private static final List<String> LIMITS = List.of(
			"entityDrawPoints", "blockEntityRenderBudget", "textDisplayLettersPerFrame",
			"textDisplayLayoutPerFrame", "signTextsPerFrame", "bannerLayersPerFrame",
			"particleMaxPerPacket", "particleMaxPerWindow", "particleLocalPerSecond");
		private final double scale;

		Preset(double scale) {
			this.scale = scale;
		}

		public static boolean affects(Field field) {
			return LIMITS.contains(field.getName());
		}

		public static String current() {
			for (Preset preset : values()) {
				if (preset.matches()) return preset.name();
			}
			return "CUSTOM";
		}

		private boolean matches() {
			for (Field field : entries()) {
				if (affects(field) && !get(field).equals(valueFor(field))) return false;
			}
			return true;
		}

		public void apply() {
			for (Field field : entries()) {
				if (affects(field)) set(field, valueFor(field));
			}
		}

		private String valueFor(Field field) {
			int base = Integer.parseInt(DEFAULTS.get(field.getName()));
			return Integer.toString((int) (base * scale));
		}
	}

	public static void restoreDefaults() {
		for (Field field : ENTRIES) set(field, DEFAULTS.get(field.getName()));
	}

	public static List<Field> entries() {
		return ENTRIES;
	}

	private static List<Field> findEntries() {
		List<Field> list = new ArrayList<>();
		for (Field field : Config.class.getDeclaredFields()) {
			if (Modifier.isStatic(field.getModifiers()) && field.isAnnotationPresent(Entry.class)) {
				list.add(field);
			}
		}
		return List.copyOf(list);
	}

	private static Path configFile() {
		return FabricLoader.getInstance().getConfigDir().resolve("crashcushion.properties");
	}

	public static void load() {
		load(configFile());
	}

	private static int formatOf(Properties props) {
		try {
			return Integer.parseInt(props.getProperty(FORMAT_KEY, "0").trim());
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	static void load(Path file) {
		if (!Files.exists(file)) {
			save(file);
			return;
		}
		Properties props = new Properties();
		try (Reader reader = Files.newBufferedReader(file)) {
			props.load(reader);
		} catch (IOException | IllegalArgumentException e) {
			LOGGER.warn("Couldn't read {}, using the defaults. It's kept as {}.broken", file, file.getFileName(), e);
			keepBroken(file);
			return;
		}
		int before = formatOf(props);
		ConfigUpgrade.run(props, before);
		format = Math.max(before, ConfigUpgrade.CURRENT);
		props.remove(FORMAT_KEY);
		for (Field field : entries()) {
			String value = (String) props.remove(field.getName());
			if (value != null && set(field, nearest(field, value.trim()))) continue;
			if (value != null) LOGGER.warn("Ignoring invalid setting {}", field.getName());
			set(field, DEFAULTS.get(field.getName()));
		}
		UNKNOWN.clear();
		UNKNOWN.putAll(props);
		if (before < ConfigUpgrade.CURRENT) save(file);
	}

	// or the next save would replace it
	private static void keepBroken(Path file) {
		try {
			Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			LOGGER.warn("Couldn't rename {}", file, e);
		}
	}

	// a number that was allowed in another version
	private static String nearest(Field field, String value) {
		if (field.getType() != int.class && field.getType() != double.class) return value;
		try {
			double number = Double.parseDouble(value);
			Entry entry = field.getAnnotation(Entry.class);
			double allowed = Math.clamp(number, entry.min(), entry.max());
			if (Double.isNaN(number) || allowed == number) return value;
			return field.getType() == int.class ? Integer.toString((int) allowed) : Double.toString(allowed);
		} catch (NumberFormatException e) {
			return value;
		}
	}

	// the value as the field's own type, or null if it isn't allowed
	private static @Nullable Object parse(Field field, String value) {
		Entry entry = field.getAnnotation(Entry.class);
		try {
			if (field.getType() == boolean.class) {
				return value.equalsIgnoreCase("true") ? Boolean.TRUE : value.equalsIgnoreCase("false") ? Boolean.FALSE : null;
			} else if (field.getType() == int.class) {
				int v = Integer.parseInt(value);
				return v < entry.min() || v > entry.max() ? null : (Object) v;
			} else if (field.getType() == double.class) {
				double v = Double.parseDouble(value);
				return !Double.isFinite(v) || v < entry.min() || v > entry.max() ? null : (Object) v;
			}
			return HudPosition.valueOf(value);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	public static boolean allows(Field field, String value) {
		return parse(field, value) != null;
	}

	public static boolean set(Field field, String value) {
		Object parsed = parse(field, value);
		if (parsed == null) return false;
		try {
			if (parsed.equals(field.get(null))) return true;
			field.set(null, parsed);
			version++;
			if (TEXT_CHECKS.contains(field.getName())) textVersion++;
			return true;
		} catch (IllegalAccessException e) {
			return false;
		}
	}

	public static boolean isDefault(Field field) {
		return get(field).equals(DEFAULTS.get(field.getName()));
	}

	// The first switch that is off and makes this setting do nothing, or null.
	public static @Nullable Field offSwitch(Field field) {
		String needs = field.getAnnotation(Entry.class).needs();
		if (needs.isEmpty()) return null;
		try {
			Field other = Config.class.getField(needs);
			Field above = other.isAnnotationPresent(Entry.class) ? offSwitch(other) : null;
			return above != null ? above : other.getBoolean(null) ? null : other;
		} catch (ReflectiveOperationException e) {
			return null;
		}
	}

	// it only recovers if that comes before disconnecting
	public static boolean recoversTooLate() {
		return recoverRendering && freezeDisconnect && freezeWatchdogSeconds > 0 && recoverSeconds >= freezeWatchdogSeconds;
	}

	public static String get(Field field) {
		try {
			return String.valueOf(field.get(null));
		} catch (IllegalAccessException e) {
			return "";
		}
	}

	public static void save() {
		save(configFile());
	}

	static void save(Path file) {
		Properties props = new Properties();
		props.putAll(UNKNOWN);
		props.setProperty(FORMAT_KEY, Integer.toString(format));
		// the others get the new default when an update changes it
		for (Field field : entries()) {
			if (!isDefault(field)) props.setProperty(field.getName(), get(field));
		}
		// If the game dies halfway, the old file has to be still there. An empty one would load as all defaults.
		Path unfinished = file.resolveSibling(file.getFileName() + ".tmp");
		try {
			try (Writer writer = Files.newBufferedWriter(unfinished)) {
				props.store(writer, "Crash Cushion, only what you changed is in here");
			}
			Files.move(unfinished, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			LOGGER.warn("Couldn't save {}", file, e);
		}
	}
}
