package com.crashcushion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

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
		}
		for (var alert : Alert.values()) assert english.has("crashcushion.alert." + alert.name()) : alert;
		for (var position : Config.HudPosition.values()) assert english.has("crashcushion.position." + position.name()) : position;
		for (var preset : Config.Preset.values()) assert english.has("crashcushion.preset." + preset.name()) : preset;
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

	public static void run() throws Exception {
		checkLanguages();
		String json = "{enabled: true, otherenabled: true, \"enabled\":true}";
		assert Takeover.disable(json, "enabled").equals("{enabled: false, otherenabled: true, \"enabled\":false}");
		assert Takeover.disable("// enabled: true", "enabled").equals("// enabled: true");
		String lumen = "{\"modules\": {\"tooltip\": {\"enabled\": true},\n\"particleSafety\": {\n\"enabled\": true, \"limitRate\": true}}}";
		assert Takeover.disable(lumen, "particleSafety.enabled").equals(lumen.replace("true, \"limit", "false, \"limit"));
		String kept = "{\n  \"tooManyParticles\": true,\n  \"blockLocalUrls\": true\n}";
		assert Takeover.disableAll(kept, java.util.Map.of("tooManyParticles", false)).equals(kept);
		assert Takeover.disableAll(kept, java.util.Map.of("tooManyParticles", true)).equals(kept.replaceFirst("true", "false"));
		Path file = Files.createTempFile("crashcushion-settings", ".properties");
		try {
			Files.writeString(file, "freezeWatchdogSeconds=20\nstopSoundMaxPerTick=32\n");
			Config.load(file);
			assert Files.readString(file).contains("configFormat=1");
			assert Config.freezeWatchdogSeconds == 20;
			assert Config.stopSoundMaxPerTick == 32;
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
			assert Config.freezeWatchdogSeconds == 20;
			Config.Preset.NORMAL.apply();
			assert Config.entityDrawPoints == 6144;
			for (var field : Config.entries()) {
				if (Config.Preset.affects(field)) assert Config.get(field).equals(Config.DEFAULTS.get(field.getName()));
			}
			assert Config.freezeWatchdogSeconds == 20;
			Config.restoreDefaults();
			for (var field : Config.entries()) {
				assert Config.get(field).equals(Config.DEFAULTS.get(field.getName()));
			}
			assert !Config.set(Config.class.getField("costDisplay"), "NaN");
			assert Files.readString(file).contains("editOtherModConfigs=false");
		} finally {
			Files.deleteIfExists(file);
		}
	}
}
