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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

// @Entry fields are shared by the settings screen and the properties file.
public class Config {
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
	}

	public enum HudPosition {
		TOP_LEFT("Top left"), TOP("Top middle"), TOP_RIGHT("Top right"), RIGHT("Right middle"),
		BOTTOM_RIGHT("Bottom right"), BOTTOM("Bottom middle"), BOTTOM_LEFT("Bottom left"), LEFT("Left middle");

		public final String label;

		HudPosition(String label) {
			this.label = label;
		}

		public HudPosition next() {
			return values()[(ordinal() + 1) % values().length];
		}
	}

	// General
	@Entry(category = "General", label = "Show protection alerts", help = "Show a short message when a limit is reached. Turning this off hides messages, including the disconnect countdown, but keeps protections active.")
	public static boolean hudStatus = true;
	@Entry(category = "General", label = "Alert position", help = "Choose where alerts appear.")
	public static HudPosition hudPosition = HudPosition.TOP_LEFT;
	@Entry(category = "General", label = "Vanilla crash fixes", help = "Checks invalid audio and clock values, item hashing, health display and other version-specific game issues.")
	public static boolean vanillaCrashFixes = true;
	@Entry(category = "General", label = "Edit other mods' settings", help = "On launch, disable overlapping checks in Lumen Tooltips, CrashFixer and NoClientExploits. A backup is saved once. Switching this off leaves previous edits in place.")
	public static boolean editOtherModConfigs = false;

	// Chat
	@Entry(category = "Chat", label = "Allow server dialogs", help = "Turn off to block all server dialogs, including menus you open yourself. You can also use /toggledialogs.")
	public static boolean allowDialogs = true;
	@Entry(category = "Chat", label = "Reject malicious dialogs", help = "Reject unsafe layouts, oversized content and rapid reopen requests. This only applies when server dialogs are allowed.")
	public static boolean dialogGuard = true;
	@Entry(category = "Chat", label = "Max dialog text characters", help = "Counts text across the entire dialog, including buttons and inputs. Formatting and obfuscated text can use extra allowance.", min = 256)
	public static int dialogMaxCharacters = 32768;
	@Entry(category = "Chat", label = "Max dialog opens per second", help = "Allows a short burst of this many opens, then refills continuously. Lower values may interrupt fast menu navigation.", min = 1)
	public static int dialogMaxPerSecond = 4;
	@Entry(category = "Chat", label = "Limit server messages", help = "Limits system and disguised chat messages. Signed player chat still goes through.")
	public static volatile boolean chatGuard = true;
	@Entry(category = "Chat", label = "Max message burst", help = "How many server messages can arrive together after a quiet period. The per-second setting controls how quickly this allowance refills.", min = 1)
	public static volatile int chatBurst = 300;
	@Entry(category = "Chat", label = "Max messages per second", help = "How many message slots refill each second. Messages that arrive with no slots left are discarded.", min = 1)
	public static volatile int chatMaxPerSecond = 200;
	@Entry(category = "Chat", label = "Limit advancement and recipe popups", help = "Combines repeated progress updates during bursts and delays recipe search refreshes. Rapid unlocks may share a notification or show none.")
	public static boolean toastGuard = true;
	@Entry(category = "Chat", label = "Max queued advancement/recipe popups", help = "Limits queued advancement and recipe popups. Zero skips new popups of these types. Unlocks still count.", min = 0)
	public static int maxQueuedToasts = 256;

	// HUD
	@Entry(category = "HUD", label = "Limit scoreboard and tab text", help = "Shortens names and scores only on your screen. Raise the limits below if ranks or team prefixes are cut off.")
	public static boolean nameLimits = true;
	@Entry(category = "HUD", label = "Max characters per scoreboard entry", help = "Limits each objective title, entry and formatted score. Longer text ends in an ellipsis.", min = 8, max = 100000)
	public static int scoreboardMaxLength = 256;
	@Entry(category = "HUD", label = "Max characters per tab name", help = "Counts the whole displayed name, including ranks and prefixes. The player's actual name stays unchanged.", min = 8, max = 100000)
	public static int tabNameMaxLength = 256;
	@Entry(category = "HUD", label = "Max tab header/footer characters", help = "Character limit for each section separately. The general HUD text limit also applies.", min = 64, max = 16384)
	public static int tabHeaderMaxLength = 1024;
	@Entry(category = "HUD", label = "Max HUD text characters", help = "Limits titles, subtitles, action bars, boss names and other on-screen messages. Raise this for custom text-based interfaces.", min = 64)
	public static int hudTextMaxLength = 4096;
	@Entry(category = "HUD", label = "Max name tag characters", help = "Limits text above entities, including the line below a player's name. It does not change the entity.", min = 64)
	public static int nameTagMaxLength = 1024;
	@Entry(category = "HUD", label = "Max characters per F3 line", help = "Shortens each debug line before measuring it. Each column also has a separate total limit.", min = 64, max = 4096)
	public static int debugLineMaxLength = 512;
	@Entry(category = "HUD", label = "Max locator bar waypoints", help = "Shows the nearest waypoints first when the locator bar is crowded. Distant markers return as you approach.", min = 1)
	public static int maxWaypointsDrawn = 256;
	@Entry(category = "HUD", label = "Max health shown on HUD", help = "Limits the number of health points drawn with vanilla crash fixes enabled. Two points make one heart. Your actual health is unchanged.", min = 20, max = 100000)
	public static int maxHealthDrawn = 2048;

	// Text
	@Entry(category = "Text", label = "Protect text and translations", help = "Checks translated text as it expands. Unsafe text can be replaced by a warning. Also controls HUD and tooltip clipping.")
	public static boolean textGuard = true;
	@Entry(category = "Text", label = "Check all client text", help = "Extends checks to ordinary components, including combined text. Turning this off keeps the translation checks.")
	public static boolean textGuardEverywhere = true;
	@Entry(category = "Text", label = "Limit text length", help = "Enforces character budgets for each text read. Translation depth and visit limits still apply when this is off.")
	public static boolean textLengthLimit = true;
	@Entry(category = "Text", label = "Max total text characters", help = "Limits the total characters read from one component tree. Keep this high for detailed text display images.", min = 256)
	public static int textMaxLiteralCharacters = 50000;
	@Entry(category = "Text", label = "Max weighted text characters", help = "Repeated translation arguments and obfuscated text share this budget. Lower it to stop expensive text earlier.", min = 256)
	public static int textMaxCharacters = 94976;
	@Entry(category = "Text", label = "Obfuscated character cost", help = "How many budget units an obfuscated character uses. Higher values allow fewer obfuscated letters in text and dialogs.", min = 1, max = 1000)
	public static int textObfuscatedWeight = 50;
	@Entry(category = "Text", label = "Max obfuscated glyphs per width", help = "Reuses a set of random glyphs for each letter width, refreshed each second. Zero restores vanilla randomness.", min = 0, max = 256)
	public static int obfuscatedGlyphPool = 8;
	@Entry(category = "Text", label = "Max translation nesting depth", help = "Limits translations inside translations. A flat list of many translated labels can still fit.", min = 1, max = 512)
	public static int textMaxTranslationDepth = 24;
	@Entry(category = "Text", label = "Max translations per text", help = "Counts every translation visited during one text read, including repeated arguments. Raise it for complex translated interfaces.", min = 1)
	public static int textMaxTranslationVisits = 3008;

	// Items
	@Entry(category = "Items", label = "Prevent bundle crashes", help = "Prevents crashes when hovering over or editing bundles. Keeps invalid stacks from turning into empty slots and handles weight calculations that overflow.")
	public static boolean bundleFix = true;
	@Entry(category = "Items", label = "Bundle tooltip warning", help = "Adds a warning to items containing a bundle with invalid contents. Hiding it leaves the bundle fix enabled if selected.")
	public static boolean bundleWarning = true;
	@Entry(category = "Items", label = "Max characters per tooltip line", help = "Shortens long item names and individual lore lines. Raise this for detailed custom items.", min = 64)
	public static int tooltipLineMaxLength = 4096;
	@Entry(category = "Items", label = "Max total tooltip characters", help = "After the combined limit is reached, remaining lines are summarised. Item data stays intact.", min = 256)
	public static int tooltipMaxLength = 131072;
	@Entry(category = "Items", label = "Limit map data", help = "Limits new maps and visible icons. Already stored maps can still receive updates.")
	public static boolean mapGuard = true;
	@Entry(category = "Items", label = "Max stored maps", help = "Stops accepting new map IDs once this many are stored. Raise this if parts of a large map wall stay blank.", min = 64)
	public static int mapMaxStored = 8192;
	@Entry(category = "Items", label = "Max new maps per second", help = "Limits how quickly new map IDs can load. Updates to familiar maps do not use this allowance.", min = 1)
	public static int mapMaxNewPerSecond = 512;
	@Entry(category = "Items", label = "Max icons per map", help = "Limits markers drawn on each map. Zero hides all icons while keeping the map image.", min = 0)
	public static int mapMaxIcons = 256;

	// Entities
	@Entry(category = "Entities", label = "Limit entity loading", help = "Queues new entities when loading limits are reached. Players bypass the spawn queue. Also enables entity drawing limits.")
	public static boolean entityGuard = true;
	@Entry(category = "Entities", label = "Highlight delayed entities", help = "Yellow boxes mark queued spawns. Red boxes mark spawns the client skipped.")
	public static boolean entityHighlight = true;
	@Entry(category = "Entities", label = "Max spawn burst points", help = "Points available after a quiet period. With default costs a pig uses 2 points and a display uses 0.25.", min = 10)
	public static double entityBurst = 4000;
	@Entry(category = "Entities", label = "Max spawn points per second", help = "Controls how quickly the spawn allowance refills. Higher values clear queues faster but allow more work each second.", min = 1)
	public static double entityRefillPerSecond = 2000;
	@Entry(category = "Entities", label = "Max loaded entity points", help = "Caps the combined loading cost of entities in your world. New arrivals can wait until others unload.", min = 100)
	public static double entityMaxLoaded = 20000;
	@Entry(category = "Entities", label = "Max queued entities", help = "Maximum number of spawns held for later. Once full, extra spawns are skipped. Zero disables waiting.", min = 0)
	public static int entityMaxQueued = 100000;
	@Entry(category = "Entities", label = "Max queue time in seconds", help = "Spawns waiting longer than this are discarded. A short timeout may leave entities missing until the server sends them again.", min = 1, max = 3600)
	public static int entityMaxWaitSeconds = 60;
	@Entry(category = "Entities", label = "Pause spawns below FPS", help = "Pauses queued spawns when average FPS falls below this and the entity count is high. Zero disables the FPS check.", min = 0, max = 240)
	public static int entityPauseBelowFps = 15;
	@Entry(category = "Entities", label = "Entity count for FPS check", help = "The FPS pause applies only above this many loaded entities. This counts individual entities, regardless of point cost.", min = 0)
	public static int entityPauseMinEntities = 2000;
	@Entry(category = "Entities", label = "Display and marker cost", help = "Loading points for text, item and block displays, markers and interaction entities. Lower costs let more load at once.", min = 0, max = 1000)
	public static double costDisplay = 0.25;
	@Entry(category = "Entities", label = "Item and projectile cost", help = "Loading points for dropped items, projectiles and other miscellaneous entities. A cost of zero bypasses spawn queuing.", min = 0, max = 1000)
	public static double costMisc = 1;
	@Entry(category = "Entities", label = "Mob cost", help = "Loading points for ordinary mobs. Higher costs make large groups wait sooner.", min = 0, max = 1000)
	public static double costMob = 2;
	@Entry(category = "Entities", label = "Large entity cost", help = "Loading points for large mobs such as ghasts and wardens, plus end crystals and lightning.", min = 0, max = 1000)
	public static double costLarge = 8;
	@Entry(category = "Entities", label = "Boss cost", help = "Loading points for each dragon or wither. Keep this within the spawn burst allowance so a boss can load.", min = 0, max = 10000)
	public static double costBoss = 100;
	@Entry(category = "Entities", label = "Dragon death animation", help = "Limits broken death timers and removes finished dragons on your client. The usual death animation still plays.")
	public static boolean dragonFix = true;
	@Entry(category = "Entities", label = "Max lightning bolts per frame", help = "Limits visible bolts even if entity loading limits are off. Zero hides the bolts without changing server damage.", min = 0, max = 16000)
	public static int lightningPerFrame = 2048;

	// Rendering
	@Entry(category = "Rendering", label = "Max entity draw points per frame", help = "Target per frame when entity limits are on. Nearby entities take priority. Equipment adds cost, so a crowd in armour uses more points.", min = 100)
	public static int entityDrawPoints = 6144;
	@Entry(category = "Rendering", label = "Limit text displays", help = "Favours nearby displays when several large images or text panels compete for space in a frame.")
	public static boolean textDisplayGuard = true;
	@Entry(category = "Rendering", label = "Max display characters per frame", help = "Drawing allowance shared by visible text displays. A 128 by 128 image uses roughly 16,500 characters. Raise this if images disappear.", min = 1024)
	public static int textDisplayLettersPerFrame = 250000;
	@Entry(category = "Rendering", label = "Max new display characters per frame", help = "Limits characters processed when splitting new display text into lines. Lower values can delay new images or animation frames.", min = 1024)
	public static int textDisplayLayoutPerFrame = 250000;
	@Entry(category = "Rendering", label = "Obfuscated display cost", help = "How many ordinary characters each obfuscated letter costs in the display budgets. Higher values limit obfuscated displays sooner.", min = 1, max = 1000)
	public static int textDisplayObfuscatedCost = 4;
	@Entry(category = "Rendering", label = "Optimise text displays", help = "Keeps prepared text between frames and draws images made of block characters as larger pieces. Skips displays outside your view. Displays should look the same.")
	public static boolean optimiseTextDisplays = true;
	@Entry(category = "Rendering", label = "Limit entity shadows", help = "Restricts expensive ground shadow calculations. Entities still appear if their shadows are skipped.")
	public static boolean shadowGuard = true;
	@Entry(category = "Rendering", label = "Max shadow checks per frame", help = "Number of ground blocks checked for entity shadows. Zero skips budgeted shadows. Raise this if shadows vanish in crowds.", min = 0)
	public static int shadowBlocksPerFrame = 65536;
	@Entry(category = "Rendering", label = "Max arrows and bee stingers per player", help = "Limits models stuck in each player while entity protection is enabled. Zero hides them without affecting damage.", min = 0, max = 10000)
	public static int maxStuckArrows = 256;

	// Blocks
	@Entry(category = "Blocks", label = "Limit block entities", help = "Controls loading, updates and drawing for blocks such as chests and signs. Nearby and clicked blocks get priority.")
	public static boolean blockEntityGuard = true;
	@Entry(category = "Blocks", label = "Max active block entities", help = "Limits regular blocks such as signs and chests. Up to 4,096 more wait inactive. Raise this if distant containers disappear.", min = 256)
	public static int blockEntityMaxTotal = 8192;
	@Entry(category = "Blocks", label = "Max lightweight block entities", help = "Separate allowance for command blocks, barrels, hoppers, dispensers and droppers. One extra command block can load for editing.", min = 1)
	public static int blockEntityMaxLightweight = 65536;
	@Entry(category = "Blocks", label = "Max block entity updates per tick", help = "Extra block entity updates wait for later ticks. Only the newest data per position is kept. Raise this if signs update slowly.", min = 1)
	public static int blockEntityUpdatesPerTick = 512;
	@Entry(category = "Blocks", label = "Max block draw points per frame", help = "Points per frame for visible block entities. Most cost 1, banners and portals cost 4, and spawners can cost more.", min = 64)
	public static int blockEntityRenderBudget = 8192;
	@Entry(category = "Blocks", label = "Max sign faces per frame", help = "Each non-empty side counts once, glowing text with an outline several times. Nearby signs take priority. Zero hides writing but leaves sign models visible.", min = 0)
	public static int signTextsPerFrame = 1024;
	@Entry(category = "Blocks", label = "Limit banner patterns", help = "Skips layers beyond the visible first 16 on banners and shields. Saved patterns are unchanged.")
	public static boolean bannerGuard = true;
	@Entry(category = "Blocks", label = "Max pattern layers per frame", help = "Placed banners and world items have separate allowances. Excess patterns disappear until there is room to draw them.", min = 0)
	public static int bannerLayersPerFrame = 4096;
	@Entry(category = "Blocks", label = "Max gateway beams per frame", help = "Limits beams above end gateways. Zero hides the beams while gateways remain usable.", min = 0)
	public static int gatewayBeamsPerFrame = 32;
	@Entry(category = "Blocks", label = "Max show-air volume in blocks", help = "Above this volume the bounding box remains visible but air markers are skipped. Volume is width times height times depth.", min = 1)
	public static int structureMaxShowAirVolume = 32768;
	@Entry(category = "Blocks", label = "Max air markers per frame", help = "Limits individual air markers drawn inside structure boxes. Zero hides these markers.", min = 0)
	public static int structureMaxMarkersPerFrame = 20000;
	@Entry(category = "Blocks", label = "Max test errors per frame", help = "Limits visible error markers for test instance blocks. Zero hides markers without changing the test result.", min = 0)
	public static int testErrorMarkersPerFrame = 256;

	// Particles
	@Entry(category = "Particles", label = "Limit particles", help = "Limits server and local particles, including fireworks, clouds, totems and repeated emitters. Large effects may look thinner.")
	public static volatile boolean particles = true;
	@Entry(category = "Particles", label = "Max particle packets per second", help = "Limits separate particle messages before they reach the game thread. One message can request many particles.", min = 1, max = 1000000)
	public static volatile int particlePacketsPerSecond = 8192;
	@Entry(category = "Particles", label = "Max particles per packet", help = "Limits particles created by a single server request. Raise this if one large effect looks sparse.", min = 1)
	public static int particleMaxPerPacket = 4096;
	@Entry(category = "Particles", label = "Max particles per refill period", help = "Shared allowance for all server particle requests. This many particles become available again over the period below.", min = 1)
	public static int particleMaxPerWindow = 32768;
	@Entry(category = "Particles", label = "Refill period in ms", help = "Time to refill an empty allowance. At 1,000 ms the allowance refills once per second. Longer periods reduce the sustained rate.", min = 50, max = 60000)
	public static int particleWindowMs = 1000;
	@Entry(category = "Particles", label = "Max local particles per second", help = "Sets the rate for client effects and a separate allowance of the same size for fireworks. Clouds also have a per-tick safety cap.", min = 100)
	public static int particleLocalPerSecond = 40000;
	@Entry(category = "Particles", label = "Max block effects per tick", help = "Limits visual events such as bone meal and block breaking. Sound-only events are excluded.", min = 1)
	public static int levelEventsPerTick = 512;

	// Sounds
	@Entry(category = "Sounds", label = "Limit /stopsound spam", help = "Skips duplicate /stopsound requests until a new sound plays.")
	public static boolean stopSoundFix = true;
	@Entry(category = "Sounds", label = "Max /stopsound calls per tick", help = "After this many /stopsound calls in one tick, further calls are ignored until the next tick. Raise this if sounds seem off.", min = 1, max = 10000)
	public static int stopSoundMaxPerTick = 512;
	@Entry(category = "Sounds", label = "Limit long sounds", help = "Limits repeated starts of music, discs and other sounds marked for streaming by the resource pack. Ordinary short sounds such as note blocks are exempt.")
	public static boolean soundSpamFix = true;
	@Entry(category = "Sounds", label = "Max identical long sounds per tick", help = "How many times one long sound can start in a tick. Raise this for maps that rapidly restart the same track.", min = 1, max = 10000)
	public static int soundMaxSamePerTick = 32;
	@Entry(category = "Sounds", label = "Max long sound starts per second", help = "Shared across all long sounds. The allowance refills continuously. Existing playback continues when the limit is reached.", min = 1, max = 10000)
	public static int soundMaxStreamingPerSecond = 256;

	// World
	@Entry(category = "World", label = "Reject invalid rotations", help = "If either yaw or pitch is invalid or too large, both angles stay unchanged. A valid teleport still moves you.")
	public static boolean rotationFix = true;
	@Entry(category = "World", label = "Max server angle in degrees", help = "Checks each yaw or pitch value sent by the server, including relative turns. Yaw can accumulate across turns, so the default allows 1,000 full turns. If either value exceeds the limit, both are ignored. Mouse movement is unaffected.", min = 360, max = 1000000)
	public static int rotationMax = 360_000;
	@Entry(category = "World", label = "Check teleport coordinates", help = "Rejects unsafe positions and movement values. The rotation check separately controls which way you face.")
	public static boolean teleportGuard = true;
	@Entry(category = "World", label = "Check explosions", help = "Rejects invalid positions, radii and knockback. Limits the size of the explosion effect drawn on your client.")
	public static boolean explosionGuard = true;
	@Entry(category = "World", label = "Max server view distance in chunks", help = "Limits how much chunk storage a server can request. This does not increase the render distance in video settings.", min = 32, max = 512)
	public static int maxViewDistance = 128;
	@Entry(category = "World", label = "Chunk ban fix", help = "Allows larger block data when loading a chunk. This can prevent repeated disconnects but can use more memory.")
	public static boolean chunkBanFix = true;

	// Connection
	@Entry(category = "Connection", label = "Add disconnect button while joining", help = "Adds a disconnect button to the loading screen when you join a server, so you can leave without waiting for the world to appear.")
	public static boolean loadingDisconnectButton = true;
	@Entry(category = "Connection", label = "Hold Esc to disconnect", help = "Holding Esc for 3 seconds always leaves the server or world, even if a server keeps opening or closing screens.")
	public static boolean holdEscToLeave = true;
	@Entry(category = "Connection", label = "Disconnect on death and dimension loops", help = "Leaves multiplayer if you keep dying or changing dimension so fast that you can't open a menu to quit. Three times within three seconds starts the countdown.")
	public static boolean dimensionLoopGuard = true;
	@Entry(category = "Connection", label = "Loop timeout", help = "Seconds a death or dimension loop has to last before disconnecting. The countdown resets when it slows down.", min = 1, max = 600)
	public static int dimensionLoopSeconds = 5;
	@Entry(category = "Connection", label = "Disconnect at sustained low FPS", help = "Disconnects after consecutive slow frames in multiplayer. Resource reloads, loading screens and unfocused windows reset the count.")
	public static boolean lowFpsDisconnect = true;
	@Entry(category = "Connection", label = "Slow frame threshold in ms", help = "A frame taking this long or longer counts as slow. At 500 ms this is about 2 FPS. Higher values are more forgiving.", min = 50, max = 600000)
	public static int lowFpsFrameMs = 500;
	@Entry(category = "Connection", label = "Max consecutive slow frames", help = "How many slow frames in a row trigger a disconnect. One faster frame resets the count.", min = 2, max = 100000)
	public static int lowFpsFrames = 6;
	@Entry(category = "Connection", label = "Disconnect on freezes", help = "Leaves the server if the game freezes, and stops what it was stuck on so you get back to the menu. Pauses during pack reloads and loss of focus.")
	public static volatile boolean freezeDisconnect = true;
	@Entry(category = "Connection", label = "Seconds frozen before disconnecting", help = "How long the game can go without a frame before it disconnects. Zero never disconnects.", min = 0, max = 3600)
	public static volatile int freezeWatchdogSeconds = 4;
	@Entry(category = "Connection", label = "Seconds frozen before disconnecting while joining", help = "How long the game can go without a frame on the joining and dimension loading screens, where slow frames are normal. Zero never disconnects.", min = 0, max = 3600)
	public static volatile int joiningFreezeSeconds = 30;
	@Entry(category = "Connection", label = "Recover from freezes and crashes", help = "Skips the frame or particles that froze or crashed the game, resets rendering and keeps you in the world. Works once every 30 seconds, and not for every freeze.")
	public static volatile boolean recoverRendering = true;
	@Entry(category = "Connection", label = "Seconds frozen before recovering", help = "How long the game can go without a frame before it tries to recover. Keep this below the disconnect time, or it disconnects first.", min = 1, max = 3600)
	public static volatile int recoverSeconds = 2;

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

	// Raise FORMAT when a setting is renamed or changes meaning, and convert the old value in upgrade.
	// New settings don't need this: they are added with their default.
	private static final int FORMAT = 1;
	private static final String FORMAT_KEY = "configFormat";

	private static int formatOf(Properties props) {
		try {
			return Integer.parseInt(props.getProperty(FORMAT_KEY, "0").trim());
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private static void upgrade(Properties props, int from) {
		// 0 to 1 only added the number itself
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
			CrashCushion.LOGGER.warn("Couldn't read {}", file, e);
			return;
		}
		int format = formatOf(props);
		if (format < FORMAT) upgrade(props, format);
		boolean missing = format < FORMAT;
		for (Field field : entries()) {
			String value = props.getProperty(field.getName());
			if (value == null) {
				missing = true;
			} else if (!set(field, value.trim())) {
				CrashCushion.LOGGER.warn("Ignoring invalid setting {}", field.getName());
			}
		}
		if (missing) save(file);
	}

	public static boolean set(Field field, String value) {
		Entry entry = field.getAnnotation(Entry.class);
		try {
			if (field.getType() == boolean.class) {
				if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) return false;
				field.setBoolean(null, Boolean.parseBoolean(value));
			} else if (field.getType() == int.class) {
				int v = Integer.parseInt(value);
				if (v < entry.min() || v > entry.max()) return false;
				field.setInt(null, v);
			} else if (field.getType() == HudPosition.class) {
				field.set(null, HudPosition.valueOf(value));
			} else if (field.getType() == double.class) {
				double v = Double.parseDouble(value);
				if (!Double.isFinite(v) || v < entry.min() || v > entry.max()) return false;
				field.setDouble(null, v);
			}
			return true;
		} catch (IllegalArgumentException | IllegalAccessException e) {
			return false;
		}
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
		try (Writer writer = Files.newBufferedWriter(file)) {
			props.store(writer, "Crash Cushion");
		} catch (IOException e) {
			CrashCushion.LOGGER.warn("Couldn't save {}", file, e);
		}
	}
}
