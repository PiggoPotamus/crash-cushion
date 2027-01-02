package com.crashcushion.config;

import java.util.List;
import java.util.Map;
import java.util.Properties;

// Brings the settings file of an older version up to date. Renaming, splitting or removing a setting needs a new step
// here and a higher number, or what people chose is lost.
final class ConfigUpgrade {
	static final int CURRENT = 2;

	// The betas saved every setting, also the ones nobody touched. These defaults are different now.
	private static final Map<String, String> BETA_DEFAULTS = Map.ofEntries(
		Map.entry("blockEntityMaxLightweight", "65536"),
		Map.entry("blockEntityMaxTotal", "8192"),
		Map.entry("blockEntityUpdatesPerTick", "512"),
		Map.entry("dialogMaxCharacters", "32768"),
		Map.entry("hudTextMaxLength", "4096"),
		Map.entry("levelEventsPerTick", "512"),
		Map.entry("lightningPerFrame", "2048"),
		Map.entry("lowFpsFrames", "6"),
		Map.entry("mapMaxIcons", "256"),
		Map.entry("mapMaxNewPerSecond", "512"),
		Map.entry("mapMaxStored", "16384"),
		Map.entry("maxQueuedToasts", "256"),
		Map.entry("nameTagMaxLength", "1024"),
		Map.entry("particlePacketsPerSecond", "8192"),
		Map.entry("scoreboardMaxLength", "256"),
		Map.entry("shadowBlocksPerFrame", "65536"),
		Map.entry("soundMaxSamePerTick", "32"),
		Map.entry("soundMaxStreamingPerSecond", "256"),
		Map.entry("stopSoundMaxPerTick", "512"),
		Map.entry("tabHeaderMaxLength", "1024"),
		Map.entry("tabNameMaxLength", "256"),
		Map.entry("textDisplayObfuscatedCost", "4"),
		Map.entry("textMaxCharacters", "94976"),
		Map.entry("textMaxTranslationVisits", "3008"),
		Map.entry("tooltipLineMaxLength", "4096"),
		Map.entry("tooltipMaxLength", "131072"));

	// Settings that are gone. Without this they would stay in the file as unknown ones.
	private static final List<String> REMOVED = List.of(
		"bedDisconnectButton", "bundleFix", "debugLineMaxLength", "dimensionLoopGuard", "dimensionLoopSeconds",
		"editOtherModConfigs", "entityPauseMinEntities", "gatewayBeamsPerFrame", "loadingDisconnectButton",
		"maxHealthDrawn", "maxStuckArrows", "maxViewDistance", "maxWaypointsDrawn", "particleWindowMs",
		"structureMaxMarkersPerFrame", "structureMaxShowAirVolume", "testErrorMarkersPerFrame"
	);

	private ConfigUpgrade() {}

	static void run(Properties props, int from) {
		if (from < 2) {
			BETA_DEFAULTS.forEach(props::remove);
			// text displays used the limit for all text
			String letters = props.getProperty("textMaxLiteralCharacters");
			if (letters != null) props.putIfAbsent("textDisplayMaxCharacters", letters);
			// these were part of it
			String fixes = props.getProperty("vanillaCrashFixes");
			if (fixes != null) {
				props.putIfAbsent("packFixes", fixes);
				props.putIfAbsent("itemFixes", fixes);
				props.putIfAbsent("recipeFixes", fixes);
			}
			REMOVED.forEach(props::remove);
		}
	}
}
