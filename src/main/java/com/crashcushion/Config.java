package com.crashcushion;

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
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// @Entry fields are shared by the settings screen and the properties file.
public class Config {
	// not the one from CrashCushion, that would load game classes
	private static final Logger LOGGER = LoggerFactory.getLogger("crashcushion");

	private static Path configFile() {
		return FabricLoader.getInstance().getConfigDir().resolve("crashcushion.properties");
	}

	@Retention(RetentionPolicy.RUNTIME)
	@Target(ElementType.FIELD)
	public @interface Entry {
		String category();
		String label();
		String help() default "";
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
	@Entry(category = "General", label = "Show alerts when something is limited", help = "Shows a short message when a limit is reached. The limits still work when this is off.")
	public static boolean hudStatus = true;
	@Entry(category = "General", label = "Alert position", help = "Choose where alerts appear.", needs = "hudStatus")
	public static HudPosition hudPosition = HudPosition.TOP_LEFT;
	@Entry(category = "General", label = "Alert size in percent", help = "Alerts that don't fit on the screen are drawn smaller.", min = 50, max = 300, needs = "hudStatus")
	public static int hudSize = 100;

	// Chat
	@Entry(category = "Chat", label = "Allow server dialogs", help = "Dialogs are menus a server can open on your screen. Same as /toggledialogs.", words = {"MENU"})
	public static boolean allowDialogs = true;
	@Entry(category = "Chat", label = "Block dangerous dialogs", help = "Blocks dialogs that are too big or open too often. Those can freeze the game.", needs = "allowDialogs", words = {"MENU", "CRASH"})
	public static boolean dialogGuard = true;
	@Entry(category = "Chat", label = "Max dialog text characters", help = "For the text and layout of one dialog. A longer dialog doesn't open.", min = 256, needs = "dialogGuard", words = {"MENU"})
	public static int dialogMaxCharacters = 30000;
	@Entry(category = "Chat", label = "Max dialog opens per second", help = "How many dialogs the server can open each second. More open a moment later.", min = 1, advanced = true, needs = "dialogGuard", words = {"MENU"})
	public static int dialogMaxPerSecond = 4;
	@Entry(category = "Chat", label = "Limit server messages", help = "Limits floods of messages from the server. Normal player chat isn't limited, but some servers send chat as server messages.", words = {"LAG"})
	public static volatile boolean chatGuard = true;
	@Entry(category = "Chat", label = "Max messages at once", help = "How many server messages can arrive together after a quiet moment.", min = 1, advanced = true, needs = "chatGuard")
	public static volatile int chatBurst = 300;
	@Entry(category = "Chat", label = "Max messages per second", help = "For a longer flood of server messages. The ones over this aren't shown.", min = 1, advanced = true, needs = "chatGuard")
	public static volatile int chatMaxPerSecond = 200;
	@Entry(category = "Chat", label = "Limit advancement and recipe popups", help = "Keeps a flood of popups from freezing the game.", words = {"LAG"})
	public static boolean toastGuard = true;
	@Entry(category = "Chat", label = "Max waiting popups", help = "How many advancement and recipe popups can wait. Zero hides all of them. You still get the advancement or recipe.", min = 0, advanced = true, needs = "toastGuard")
	public static int maxQueuedToasts = 250;

	// HUD
	@Entry(category = "HUD", label = "Limit scoreboard and tab text", help = "Cuts off very long names and scores. Raise the advanced limits if ranks or team prefixes are cut off.")
	public static boolean nameLimits = true;
	@Entry(category = "HUD", label = "Max characters per scoreboard entry", help = "For the title, each name and each score. Longer text is cut off.", min = 8, max = 100000, advanced = true, needs = "nameLimits")
	public static int scoreboardMaxLength = 250;
	@Entry(category = "HUD", label = "Max characters per tab name", help = "Counts the whole name, including ranks and prefixes.", min = 8, max = 100000, advanced = true, needs = "nameLimits")
	public static int tabNameMaxLength = 250;
	@Entry(category = "HUD", label = "Max tab header/footer characters", help = "For the text above and below the player list.", min = 64, max = 16384, advanced = true, needs = "textGuard")
	public static int tabHeaderMaxLength = 4000;
	@Entry(category = "HUD", label = "Max HUD text characters", help = "For titles, action bars, boss names and similar text. Raise this if a server's custom HUD is cut off.", min = 64, needs = "textGuard")
	public static int hudTextMaxLength = 4000;
	@Entry(category = "HUD", label = "Max name tag characters", help = "Limits text above entities, including the line below a player's name.", min = 64, needs = "textGuard", words = {"NAMETAG"})
	public static int nameTagMaxLength = 1000;

	// Text
	@Entry(category = "Text", label = "Block text that crashes the game", help = "Replaces dangerous text with a warning. The limits for HUD text, name tags and tooltips only work while this is on.", words = {"CRASH"})
	public static boolean textGuard = true;
	@Entry(category = "Text", label = "Also check normal text", help = "Checks all text. Off only checks translated text.", advanced = true, needs = "textGuard")
	public static boolean textGuardEverywhere = true;
	@Entry(category = "Text", label = "Limit text length", help = "Replaces text that is far too long with a warning.", needs = "textGuard")
	public static boolean textLengthLimit = true;
	@Entry(category = "Text", label = "Max characters in one text", help = "For each chat message, sign line or text display. Longer text is replaced with a warning.", min = 256, needs = "textLengthLimit", words = {"IMAGE"})
	public static int textMaxLiteralCharacters = 50000;
	@Entry(category = "Text", label = "Max repeated and obfuscated characters", help = "For text repeated by translations and for obfuscated (flickering) letters. One of those counts as 50 by default.", min = 256, advanced = true, needs = "textLengthLimit", words = {"OBFUSCATED"})
	public static int textMaxCharacters = 100000;
	@Entry(category = "Text", label = "Obfuscated letter cost in one text", help = "How many normal letters one obfuscated (flickering) letter counts as.", min = 1, max = 1000, advanced = true, words = {"OBFUSCATED"})
	public static int textObfuscatedWeight = 50;
	@Entry(category = "Text", label = "Variety of obfuscated letters", help = "How many different letters obfuscated text flickers through, for each letter width. Zero uses all of them like vanilla, which is slower.", min = 0, max = 256, advanced = true, needs = "textGuard", words = {"OBFUSCATED"})
	public static int obfuscatedGlyphPool = 8;
	@Entry(category = "Text", label = "Max translations inside each other", help = "How many layers deep one translation can contain another.", min = 1, max = 512, advanced = true, needs = "textGuard")
	public static int textMaxTranslationDepth = 24;
	@Entry(category = "Text", label = "Max translations per text", help = "How many translations one text can have. Raise this if a server's menu shows a warning.", min = 1, advanced = true, needs = "textGuard")
	public static int textMaxTranslationVisits = 3000;
	@Entry(category = "Text", label = "Limit text displays", help = "Text displays are floating text in the world. When there is too much of it on screen, only the nearest ones are drawn.", words = {"LAG", "HIDDEN"})
	public static boolean textDisplayGuard = true;
	@Entry(category = "Text", label = "Max characters in all text displays", help = "For all text displays on screen together. Far ones are hidden first. Pictures made of text need a lot, about 16,500 for a 128 by 128 one.", min = 1024, needs = "textDisplayGuard", words = {"HIDDEN", "IMAGE"})
	public static int textDisplayLettersPerFrame = 250000;
	@Entry(category = "Text", label = "Max new text display letters per frame", help = "New or changed text over this shows up a few frames later.", min = 1024, advanced = true, needs = "textDisplayGuard")
	public static int textDisplayLayoutPerFrame = 250000;
	@Entry(category = "Text", label = "Obfuscated letter cost in displays", help = "How many normal letters one obfuscated (flickering) letter counts as.", min = 1, max = 1000, advanced = true, needs = "textDisplayGuard", words = {"OBFUSCATED"})
	public static int textDisplayObfuscatedCost = 6;
	@Entry(category = "Text", label = "Optimise text displays", help = "Draws text displays faster and skips the ones you can't see. They should look the same.", words = {"LAG", "FAST", "IMAGE"})
	public static boolean optimiseTextDisplays = true;

	// Items
	@Entry(category = "Items", label = "Max characters per tooltip line", help = "Shortens long item names and lore lines.", min = 64, needs = "textGuard")
	public static int tooltipLineMaxLength = 4000;
	@Entry(category = "Items", label = "Max total tooltip characters", help = "For all lines of a tooltip together. Lines that no longer fit are left out.", min = 256, needs = "textGuard")
	public static int tooltipMaxLength = 130000;
	@Entry(category = "Items", label = "Limit maps", help = "Limits how many maps load and how many icons each one shows.", words = {"LAG"})
	public static boolean mapGuard = true;
	@Entry(category = "Items", label = "Max loaded maps", help = "No new maps load after this many. If parts of a big map wall stay blank, raise this and rejoin.", min = 64, advanced = true, needs = "mapGuard", words = {"HIDDEN"})
	public static int mapMaxStored = 16384;
	@Entry(category = "Items", label = "Max new maps per second", help = "Maps over this load a moment later.", min = 1, advanced = true, needs = "mapGuard")
	public static int mapMaxNewPerSecond = 500;
	@Entry(category = "Items", label = "Max icons per map", help = "How many icons each map can show. Zero hides all of them.", min = 0, advanced = true, needs = "mapGuard")
	public static int mapMaxIcons = 300;

	// Entities
	@Entry(category = "Entities", label = "Limit entities", help = "Entities are mobs, items, displays and other things that aren't blocks. With too many, new ones appear bit by bit and far ones are hidden.", words = {"LAG", "HIDDEN"})
	public static boolean entityGuard = true;
	@Entry(category = "Entities", label = "Show boxes for missing entities", help = "Yellow: still waiting to appear. Red: left out because there were too many.", needs = "entityGuard", words = {"HIDDEN"})
	public static boolean entityHighlight = true;
	@Entry(category = "Entities", label = "Max entity draw points per frame", help = "Far entities are hidden first. A dropped item is 1 point, a mob 3 or more, plus 3 for each item it wears or holds. Raise this if mobs or armour stands disappear.", min = 100, needs = "entityGuard", words = {"LAG", "HIDDEN", "ARMOR"})
	public static int entityDrawPoints = 6144;
	@Entry(category = "Entities", label = "Max players shown", help = "The nearest players are shown first. Raise this if players disappear in crowds.", min = 0, max = 10000, words = {"LAG", "HIDDEN"})
	public static int maxPlayersDrawn = 200;
	@Entry(category = "Entities", label = "Limit entity shadows", help = "Leaves out the round shadows under some entities when there are too many or they are huge.", words = {"LAG"})
	public static boolean shadowGuard = true;
	@Entry(category = "Entities", label = "Limit dragon death animation", help = "Keeps a broken dragon death animation from freezing the game. The normal one still plays.", words = {"CRASH"})
	public static boolean dragonFix = true;
	@Entry(category = "Entities", label = "Max entity points at once", help = "How many points can load together. A pig is 2 points and a display 0.25.", min = 10, advanced = true, needs = "entityGuard")
	public static double entityBurst = 4000;
	@Entry(category = "Entities", label = "Max entity points per second", help = "For a longer flood of entities. Higher loads waiting ones faster but can lag.", min = 1, advanced = true, needs = "entityGuard", words = {"LAG"})
	public static double entityRefillPerSecond = 2000;
	@Entry(category = "Entities", label = "Max loaded entity points", help = "All loaded entities together. Over this, new ones wait until others are gone.", min = 100, advanced = true, needs = "entityGuard", words = {"HIDDEN"})
	public static double entityMaxLoaded = 20000;
	@Entry(category = "Entities", label = "Max players loaded", help = "Players over this wait until others leave. A server can add thousands of fake players to freeze your game.", min = 1, max = 10000, advanced = true, words = {"HIDDEN", "CRASH"})
	public static int maxPlayersLoaded = 1000;
	@Entry(category = "Entities", label = "Max waiting entities", help = "Entities over this are left out. Zero means none wait.", min = 0, advanced = true, needs = "entityGuard", words = {"HIDDEN"})
	public static int entityMaxQueued = 100000;
	@Entry(category = "Entities", label = "Max waiting time in seconds", help = "After this an entity is left out until the server sends it again.", min = 1, max = 3600, advanced = true, needs = "entityGuard", words = {"HIDDEN"})
	public static int entityMaxWaitSeconds = 60;
	@Entry(category = "Entities", label = "Pause new entities below FPS", help = "New entities wait while your FPS is below this and more than 2,000 are loaded. Zero turns this off.", min = 0, max = 240, advanced = true, needs = "entityGuard", words = {"LAG"})
	public static int entityPauseBelowFps = 15;
	@Entry(category = "Entities", label = "Points per display or marker", help = "For text, item and block displays, markers and interaction entities. Higher means fewer of them can load. Zero means they never wait.", min = 0, max = 1000, advanced = true, needs = "entityGuard")
	public static double costDisplay = 0.25;
	@Entry(category = "Entities", label = "Points per dropped item or projectile", help = "Also for other small entities. Higher means fewer of them can load. Zero means they never wait.", min = 0, max = 1000, advanced = true, needs = "entityGuard")
	public static double costMisc = 1;
	@Entry(category = "Entities", label = "Points per mob", help = "For ordinary mobs. Higher means fewer of them can load. Zero means they never wait.", min = 0, max = 1000, advanced = true, needs = "entityGuard")
	public static double costMob = 2;
	@Entry(category = "Entities", label = "Points per large mob", help = "For ghasts, wardens and similar, plus end crystals and lightning. Higher means fewer of them can load. Zero means they never wait.", min = 0, max = 1000, advanced = true, needs = "entityGuard")
	public static double costLarge = 8;
	@Entry(category = "Entities", label = "Points per boss", help = "For each dragon or wither. If this is higher than the max loaded entity points, bosses never load. Zero means they never wait.", min = 0, max = 10000, advanced = true, needs = "entityGuard")
	public static double costBoss = 100;
	@Entry(category = "Entities", label = "Max lightning bolts per frame", help = "Lightning over this isn't drawn. Zero hides all of it.", min = 0, max = 16000, advanced = true, words = {"HIDDEN"})
	public static int lightningPerFrame = 2000;
	@Entry(category = "Entities", label = "Max shadow checks per frame", help = "How many ground blocks are checked for shadows. Raise this if shadows vanish in crowds. Zero hides them all.", min = 0, advanced = true, needs = "shadowGuard", words = {"HIDDEN"})
	public static int shadowBlocksPerFrame = 65000;

	// Blocks
	@Entry(category = "Blocks", label = "Limit block entities", help = "Block entities are blocks with extra data, such as chests, signs and banners. With too many, the far ones are hidden.", words = {"LAG", "HIDDEN"})
	public static boolean blockEntityGuard = true;
	@Entry(category = "Blocks", label = "Max loaded block entities", help = "For blocks such as signs and chests. Raise this if distant ones disappear.", min = 256, needs = "blockEntityGuard", words = {"HIDDEN"})
	public static int blockEntityMaxTotal = 8000;
	@Entry(category = "Blocks", label = "Max block draw points per frame", help = "Far ones are hidden first. Most count as 1 point, banners and portals 4, campfires up to 9. Raise this if chests or signs disappear.", min = 64, needs = "blockEntityGuard", words = {"LAG", "HIDDEN"})
	public static int blockEntityRenderBudget = 8192;
	@Entry(category = "Blocks", label = "Limit banner patterns", help = "Limits how many banner and shield patterns are drawn.", words = {"LAG"})
	public static boolean bannerGuard = true;
	@Entry(category = "Blocks", label = "Max simple block entities", help = "For blocks without anything extra to draw, such as command blocks, hoppers, barrels and furnaces. You can still open a command block over this limit.", min = 1, advanced = true, needs = "blockEntityGuard")
	public static int blockEntityMaxLightweight = 65000;
	@Entry(category = "Blocks", label = "Max block entity updates per tick", help = "Changes over this show up a moment later. There are 20 ticks in a second. Raise this if signs change slowly.", min = 1, advanced = true, needs = "blockEntityGuard")
	public static int blockEntityUpdatesPerTick = 500;
	@Entry(category = "Blocks", label = "Max sign texts per frame", help = "How many sign texts are drawn. Far ones are hidden first, the sign stays. Zero hides all sign text.", min = 0, advanced = true, needs = "blockEntityGuard", words = {"HIDDEN"})
	public static int signTextsPerFrame = 1024;
	@Entry(category = "Blocks", label = "Max pattern layers per frame", help = "How many banner patterns are drawn. Banners over this look plain.", min = 0, advanced = true, needs = "bannerGuard", words = {"HIDDEN"})
	public static int bannerLayersPerFrame = 4096;

	// Particles
	@Entry(category = "Particles", label = "Limit particles", help = "Limits particles from the server and from your own game. Large effects may look thinner.", words = {"LAG"})
	public static volatile boolean particles = true;
	@Entry(category = "Particles", label = "Max server particles per second", help = "For all particle effects from the server together. Particles over this are left out.", min = 1, advanced = true, needs = "particles", words = {"HIDDEN"})
	public static int particleMaxPerWindow = 32768;
	@Entry(category = "Particles", label = "Max particles in one effect", help = "For one effect from the server. Raise this if a big effect looks thin.", min = 1, advanced = true, needs = "particles", words = {"HIDDEN"})
	public static int particleMaxPerPacket = 4096;
	@Entry(category = "Particles", label = "Max server particle effects per second", help = "One /particle command is one effect, however many particles it has.", min = 1, max = 1000000, advanced = true, needs = "particles")
	public static volatile int particlePacketsPerSecond = 30000;
	@Entry(category = "Particles", label = "Max normal game particles per second", help = "For particles your game makes by itself, such as from torches and spawners.", min = 100, advanced = true, needs = "particles")
	public static int particleLocalPerSecond = 40000;
	@Entry(category = "Particles", label = "Max block effects per tick", help = "For effects such as breaking blocks and bone meal.", min = 1, advanced = true, needs = "particles")
	public static int levelEventsPerTick = 500;

	// Sounds
	@Entry(category = "Sounds", label = "Limit /stopsound spam", help = "Ignores repeated /stopsound commands when there is nothing new to stop.")
	public static boolean stopSoundFix = true;
	@Entry(category = "Sounds", label = "Limit sound spam", help = "Limits music, discs and other long sounds that start again and again.", words = {"LAG"})
	public static boolean soundSpamFix = true;
	@Entry(category = "Sounds", label = "Max /stopsound calls per tick", help = "How many /stopsound commands can run in a tick. Raise this if sounds keep playing when they should stop.", min = 1, max = 10000, advanced = true, needs = "stopSoundFix")
	public static int stopSoundMaxPerTick = 500;
	@Entry(category = "Sounds", label = "Max starts of one long sound per tick", help = "How many times one long sound can start in a tick. Raise this for maps that rapidly restart the same track.", min = 1, max = 10000, advanced = true, needs = "soundSpamFix")
	public static int soundMaxSamePerTick = 30;
	@Entry(category = "Sounds", label = "Max long sound starts per second", help = "How many long sounds can start each second, all of them together.", min = 1, max = 10000, advanced = true, needs = "soundSpamFix")
	public static int soundMaxStreamingPerSecond = 250;

	// Crash fixes
	@Entry(category = "Fixes", label = "Vanilla crash fixes", help = "Fixes many crashes in Minecraft itself, such as broken sounds, items, recipes, world borders and resource packs. Leave this on.", words = {"CRASH"})
	public static boolean vanillaCrashFixes = true;
	@Entry(category = "Fixes", label = "Prevent bundle crashes", help = "Stops crashes when you hover over or use a bundle with broken items. The items stay in it.", words = {"CRASH"})
	public static boolean bundleFix = true;
	@Entry(category = "Fixes", label = "Warn about broken bundles", help = "Shows a red line on items that would crash the game without this mod.", words = {"CRASH"})
	public static boolean bundleWarning = true;
	@Entry(category = "Fixes", label = "Block impossible teleports", help = "Ignores teleports far outside the world and slows down extreme speeds. Both can freeze the game.", words = {"CRASH"})
	public static boolean teleportGuard = true;
	@Entry(category = "Fixes", label = "Chunk ban fix", help = "A block or item with too much data can kick you every time you come near it. This lets it load.", words = {"KICK"})
	public static boolean chunkBanFix = true;
	@Entry(category = "Fixes", label = "Block impossible explosions", help = "Ignores explosions with impossible values and limits the particles of huge ones.", advanced = true, words = {"CRASH"})
	public static boolean explosionGuard = true;
	@Entry(category = "Fixes", label = "Ignore impossible turns", help = "Ignores turns from the server that are far too big and could freeze the game. Teleports still move you.", advanced = true, words = {"CRASH"})
	public static boolean rotationFix = true;
	@Entry(category = "Fixes", label = "Max turn by the server in degrees", help = "How far a server can turn you at once. Your mouse isn't affected.", min = 360, max = 1000000, advanced = true, needs = "rotationFix")
	public static int rotationMax = 360_000;

	// Connection
	@Entry(category = "Connection", label = "Add disconnect button while joining", help = "Adds a button to the loading screen, so you can leave a server before the world appears.", words = {"KICK"})
	public static boolean loadingDisconnectButton = true;
	@Entry(category = "Connection", label = "Hold Esc to disconnect", help = "Holding Esc for about 3 seconds always leaves the server or world, even if a server keeps opening or closing screens.", words = {"KICK"})
	public static boolean holdEscToLeave = true;
	@Entry(category = "Connection", label = "Ignore server resource packs", help = "Tells servers you loaded their pack without actually downloading it.", words = {"PACK"})
	public static volatile boolean skipServerPacks = false;
	@Entry(category = "Connection", label = "Disconnect when FPS stays very low", help = "Disconnects when several frames in a row are very slow. Only in multiplayer.", words = {"LAG", "KICK"})
	public static boolean lowFpsDisconnect = true;
	@Entry(category = "Connection", label = "Disconnect on freezes", help = "Leaves the server if the game freezes, so you get back to the menu. Only in multiplayer.", words = {"KICK", "CRASH"})
	public static volatile boolean freezeDisconnect = true;
	@Entry(category = "Connection", label = "Freeze seconds before disconnecting", help = "How long the game can go without a frame before it disconnects. Zero never disconnects.", min = 0, max = 3600, needs = "freezeDisconnect", words = {"KICK", "CRASH"})
	public static volatile int freezeWatchdogSeconds = 4;
	@Entry(category = "Connection", label = "Recover from freezes and crashes", help = "Removes what froze or crashed the game, such as one entity, and keeps you in the world. If it still keeps crashing, you go back to the menu. It can't save every freeze.", words = {"KICK", "CRASH"})
	public static volatile boolean recoverRendering = true;
	@Entry(category = "Connection", label = "Freeze seconds before recovering", help = "How long the game can go without a frame before it tries to recover. Keep this below the disconnect time, or it disconnects first.", min = 1, max = 3600, advanced = true, needs = "recoverRendering", words = {"CRASH"})
	public static volatile int recoverSeconds = 2;
	@Entry(category = "Connection", label = "Freeze seconds while joining", help = "How long the game can go without a frame on the joining and dimension loading screens before it disconnects (slow frames are normal there). Zero never disconnects.", min = 0, max = 3600, advanced = true, needs = "freezeDisconnect", words = {"KICK", "CRASH"})
	public static volatile int joiningFreezeSeconds = 30;
	@Entry(category = "Connection", label = "Slow frame time in ms", help = "A frame that takes this long or longer counts as slow. 500 ms is about 2 FPS.", min = 50, max = 600000, advanced = true, needs = "lowFpsDisconnect", words = {"LAG"})
	public static int lowFpsFrameMs = 500;
	@Entry(category = "Connection", label = "Slow frames before disconnecting", help = "How many slow frames in a row trigger a disconnect. One faster frame starts the count again.", min = 2, max = 100000, advanced = true, needs = "lowFpsDisconnect", words = {"LAG", "KICK"})
	public static int lowFpsFrames = 20;

	// Fixed limits. These used to be settings, but nobody needs to change them.
	public static int debugLineMaxLength = 512;
	public static int maxWaypointsDrawn = 256;
	public static int maxHealthDrawn = 2048;
	public static int entityPauseMinEntities = 2000;
	public static int maxStuckArrows = 256;
	public static int gatewayBeamsPerFrame = 32;
	public static int structureMaxShowAirVolume = 32768;
	public static int structureMaxMarkersPerFrame = 20000;
	public static int testErrorMarkersPerFrame = 256;
	public static int maxViewDistance = 128;
	public static int particleWindowMs = 1000;

	public static final Map<String, String> DEFAULTS = new HashMap<>();
	private static final List<Field> ENTRIES = findEntries();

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

	public static boolean toggleDialogs() {
		allowDialogs = !allowDialogs;
		save();
		return allowDialogs;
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

	public static void load() {
		load(configFile());
	}

	// New settings are added with their default. Older files are only saved again with this number.
	private static final int FORMAT = 1;
	private static final String FORMAT_KEY = "configFormat";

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
			LOGGER.warn("Couldn't read {}", file, e);
			return;
		}
		boolean missing = formatOf(props) < FORMAT;
		for (Field field : entries()) {
			String value = props.getProperty(field.getName());
			if (value == null) {
				missing = true;
			} else if (!set(field, value.trim())) {
				LOGGER.warn("Ignoring invalid setting {}", field.getName());
			}
		}
		if (missing) save(file);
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
			field.set(null, parsed);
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

	private static void save(Path file) {
		Properties props = new Properties();
		props.setProperty(FORMAT_KEY, Integer.toString(FORMAT));
		for (Field field : entries()) {
			props.setProperty(field.getName(), get(field));
		}
		// If the game dies halfway, the old file has to be still there. An empty one would load as all defaults.
		Path unfinished = file.resolveSibling(file.getFileName() + ".tmp");
		try {
			try (Writer writer = Files.newBufferedWriter(unfinished)) {
				props.store(writer, "Crash Cushion");
			}
			Files.move(unfinished, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			LOGGER.warn("Couldn't save {}", file, e);
		}
	}
}
