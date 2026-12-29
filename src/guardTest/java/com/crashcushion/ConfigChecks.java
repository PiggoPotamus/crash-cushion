package com.crashcushion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;

public final class ConfigChecks {
	private static JsonObject language(String locale) throws Exception {
		String path = "/assets/crashcushion/lang/" + locale + ".json";
		try (var stream = ConfigChecks.class.getResourceAsStream(path)) {
			assert stream != null : path;
			return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	private static void checkLanguages() throws Exception {
		var english = language("en_us");
		for (var field : Config.entries()) {
			var entry = field.getAnnotation(Config.Entry.class);
			String key = "crashcushion.option." + field.getName();
			assert english.has("crashcushion.tab." + entry.category()) : entry.category();
			assert english.get(key).getAsString().equals(entry.label()) : key;
			assert !entry.help().isBlank() : key;
			assert english.get(key + ".help").getAsString().equals(entry.help()) : key;
			for (String words : entry.words()) assert english.has("crashcushion.words." + words) : words;
			if (!entry.needs().isEmpty()) {
				var other = Config.class.getField(entry.needs());
				// some switches are fixed in older versions
				assert other.getType() == boolean.class && !other.equals(field) : key;
			}
		}
		for (String key : new String[]{"", ".toggle", ".help", ".changed"}) assert english.has("crashcushion.advanced" + key) : key;
		for (var alert : Alert.values()) assert english.has("crashcushion.alert." + alert.name()) : alert;
		assert english.get("crashcushion.alert.TEXT").getAsString().equals("Long text blocked");
		assert english.get("crashcushion.alert.TEXT_CUT").getAsString().equals("Long text shortened");
		for (Alert alert : new Alert[]{Alert.BLOCK_ENTITIES, Alert.BLOCK_UPDATES, Alert.SIGN_TEXT, Alert.DIALOG_SPAM}) {
			assert english.get("crashcushion.alert." + alert).getAsString().split("%s", -1).length == 2 : alert;
		}
		for (var position : Config.HudPosition.values()) assert english.has("crashcushion.position." + position.name()) : position;
		for (var preset : Config.Preset.values()) assert english.has("crashcushion.preset." + preset.name() + ".short") : preset;
		for (String locale : new String[]{"de_de", "es_es", "fr_fr", "ja_jp", "ko_kr", "ru_ru", "zh_cn"}) {
			var translations = language(locale);
			assert translations.keySet().equals(english.keySet()) : locale;
			for (String key : english.keySet()) {
				String value = translations.get(key).getAsString();
				assert !value.isBlank() : locale + " " + key;
				String source = english.get(key).getAsString();
				assert value.split("%s", -1).length == source.split("%s", -1).length : locale + " " + key;
				assert !value.replace("%%", "").replace("%s", "").contains("%") : locale + " " + key;
			}
		}
	}

	// The normal page has to stay short, and no tab may be empty while the advanced settings are hidden.
	private static void checkAdvanced() {
		var tabs = new HashSet<String>();
		var normalTabs = new HashSet<String>();
		int normal = 0;
		for (var field : Config.entries()) {
			var entry = field.getAnnotation(Config.Entry.class);
			tabs.add(entry.category());
			if (entry.advanced()) continue;
			normal++;
			normalTabs.add(entry.category());
		}
		assert normal <= 49 : normal;
		assert normal < Config.entries().size();
		assert normalTabs.equals(tabs) : normalTabs;
	}

	// Ones that never stop go quiet, and come back after a minute without them. Short ones always show.
	private static void alerts() {
		for (Alert alert : new Alert[]{Alert.BLOCK_ENTITIES, Alert.BLOCK_UPDATES, Alert.SIGN_TEXT}) {
			alert.hit();
			assert !alert.visible(System.currentTimeMillis()) : alert;
		}
		assert Alert.recentMessages(5000) == null;
		assert Alert.recent(5000).equals("none");
		Alert.leftServer();
		Alert.BLOCK_ENTITIES.skipped();
		Alert.BLOCK_ENTITIES.finishFrame();
		long start = System.currentTimeMillis();
		assert Alert.BLOCK_ENTITIES.visible(start);
		Alert.BLOCK_ENTITIES.hitAt(start + 4000);
		Alert.BLOCK_ENTITIES.hitAt(start + 8000);
		assert !Alert.BLOCK_ENTITIES.visible(start + 10001);
		Alert.leftServer();
		// a player farm never stops either
		for (int i = 0; i <= 11_000; i += 1000) Alert.PLAYERS.hitAt(start + i);
		assert Alert.PLAYERS.visible(start + 9999) && !Alert.PLAYERS.visible(start + 11_000);
		Alert.leftServer();
		long now = 1_000_000;
		for (; now < 1_009_000; now += 50) {
			Alert.SHADOW.hitAt(now);
			Alert.CHAT.hitAt(now);
			assert Alert.SHADOW.visible(now) && Alert.CHAT.visible(now);
		}
		for (; now < 1_090_000; now += 50) {
			Alert.SHADOW.hitAt(now);
			Alert.CHAT.hitAt(now);
		}
		assert !Alert.SHADOW.visible(now) && Alert.CHAT.visible(now);
		Alert.SHADOW.hitAt(now += 50_000);
		assert !Alert.SHADOW.visible(now);
		Alert.SHADOW.hitAt(now += 61_000);
		assert Alert.SHADOW.visible(now) && !Alert.SHADOW.visible(now + 5000);
		for (int i = 0; i < 10; i++) {
			Alert.SHADOW.hitAt(now += 20_000);
			assert Alert.SHADOW.visible(now) : i;
		}
	}

	public static void run() throws Exception {
		checkLanguages();
		checkAdvanced();
		Path file = Files.createTempFile("crashcushion-settings", ".properties");
		try {
			// the old file stays as it was until the new one is finished
			Files.writeString(file, "hudSize=150\n");
			Path same = Files.createLink(file.resolveSibling(file.getFileName() + ".old"), file);
			Config.load(file);
			String before = Files.readString(same);
			Files.delete(same);
			assert before.equals("hudSize=150\n") : "saved over the old file";
			assert Files.readString(file).contains("hudSize=150") && Files.readString(file).contains("configFormat=1");
			try (var code = Config.class.getResourceAsStream("Config.class")) {
				// it's used before the game is ready, so it can't load that class
				assert !new String(code.readAllBytes(), StandardCharsets.ISO_8859_1).contains("com/crashcushion/CrashCushion");
			}
			alerts();
			assert Config.mapMaxIcons == 300;
			Files.writeString(file, "lowFpsFrames=30\nmapMaxIcons=250\nbundleFix=typo\nstopSoundMaxPerTick=32\nmaxStuckArrows=5\n");
			Config.load(file);
			assert Files.readString(file).contains("configFormat=1");
			assert Config.lowFpsFrames == 30;
			assert Config.mapMaxIcons == 250;
			assert Config.stopSoundMaxPerTick == 32;
			// no longer a setting, so the old value is ignored and leaves the file
			assert Config.maxStuckArrows == 256;
			assert !Files.readString(file).contains("maxStuckArrows");
			assert !Config.set(Config.class.getField("bundleFix"), "typo");
			assert Config.bundleFix;
			assert Config.Preset.current().equals("NORMAL");
			Config.entityDrawPoints++;
			assert Config.Preset.current().equals("CUSTOM");
			assert Config.entries().stream().filter(Config.Preset::affects).count() == 9;
			for (var preset : Config.Preset.values()) {
				preset.apply();
				assert Config.Preset.current().equals(preset.name());
			}
			Config.Preset.STRICT.apply();
			assert Config.entityDrawPoints == 3072;
			Config.Preset.LIGHT.apply();
			Config.Preset.LIGHT.apply();
			assert Config.entityDrawPoints == 9216;
			assert Config.lowFpsFrames == 30;
			Config.Preset.NORMAL.apply();
			assert Config.entityDrawPoints == 6144;
			for (var field : Config.entries()) {
				if (Config.Preset.affects(field)) assert Config.get(field).equals(Config.DEFAULTS.get(field.getName()));
			}
			assert Config.lowFpsFrames == 30;
			assert Config.mapMaxIcons == 250;
			Config.restoreDefaults();
			assert Config.mapMaxIcons == 300;
			for (var field : Config.entries()) {
				assert Config.get(field).equals(Config.DEFAULTS.get(field.getName()));
			}
			assert !Config.set(Config.class.getField("costDisplay"), "NaN");
			var header = Config.class.getField("tabHeaderMaxLength");
			assert !Config.allows(header, "63") && !Config.allows(header, "16385") && !Config.allows(header, "") && Config.allows(header, "64");
			assert Config.tabHeaderMaxLength == 4000 : "asking changed it";
			var size = Config.class.getField("hudSize");
			assert Config.allows(size, "50") && Config.allows(size, "300") && !Config.allows(size, "49") && !Config.allows(size, "301");
			var letters = Config.class.getField("textMaxLiteralCharacters");
			assert Config.offSwitch(letters) == null;
			Config.textLengthLimit = false;
			assert Config.offSwitch(letters).getName().equals("textLengthLimit");
			Config.textGuard = false;
			assert Config.offSwitch(letters).getName().equals("textGuard");
			Config.textGuard = Config.textLengthLimit = true;
			assert Config.isDefault(letters) && !Config.recoversTooLate();
			// players have a limit of their own, also with entity limits and presets off
			for (String name : new String[]{"maxPlayersDrawn", "maxPlayersLoaded"}) {
				var players = Config.class.getField(name);
				Config.entityGuard = false;
				assert Config.offSwitch(players) == null : name;
				Config.entityGuard = true;
				assert !Config.Preset.affects(players) : name;
			}
			assert Files.readString(file).contains("skipServerPacks=false");
		} finally {
			Files.deleteIfExists(file);
		}
	}
}
