package com.crashcushion;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

// Other mods with the same protections. Two limits on one thing means the stricter one wins, whatever
// the settings here say, and some drop what this mod would only delay or repair. If the player allows
// it, turn those off before the other mods load their configs. Checks this mod doesn't have stay on,
// and so do the ones whose counterpart is switched off here.
public class Takeover implements PreLaunchEntrypoint {
	private record Overlap(String mod, String file, Map<String, Boolean> replaced) {}

	private static List<Overlap> overlaps() {
		return List.of(
			new Overlap("lumen_tooltips", "lumen_tooltips.json", Map.of(
				"translationCrashFix", Config.textGuard,
				"particleSafety.enabled", Config.particles)),
			new Overlap("crashfixer", "crashfixer.json5", Map.of(
				"elderGuardianParticleFix", Config.particles,
				"particleSpawnThrottle", Config.particles,
				"particlePacketClamp", Config.particles,
				"translationRecursionFix", Config.textGuard,
				"translationPayloadGuard", Config.textGuard,
				"entitySpamProtection", Config.entityGuard,
				"entityOverflowHighlight", Config.entityGuard,
				"entityNameSanitizer", Config.textGuard,
				"textDisplaySanitizer", Config.textDisplayGuard)),
			// it skips bad teleports without answering them, and the server then ignores your movement
			new Overlap("noclientexploits", "noclientexploits.json", Map.of(
				"illegalPosLook", Config.teleportGuard && Config.rotationFix,
				"explosionVelocity", Config.explosionGuard,
				"tooManyParticles", Config.particles)));
	}

	@Override
	public void onPreLaunch() {
		Config.load();
		Path dir = FabricLoader.getInstance().getConfigDir();
		for (Overlap other : overlaps()) {
			if (!FabricLoader.getInstance().isModLoaded(other.mod())) continue;
			if (Config.editOtherModConfigs) {
				edit(dir.resolve(other.file()), text -> disableAll(text, other.replaced()));
			} else {
				CrashCushion.LOGGER.info("{} has some of the same protections. \"Edit other mods' settings\" can turn those off", other.mod());
			}
		}
	}

	static String disableAll(String text, Map<String, Boolean> replaced) {
		for (var option : replaced.entrySet()) {
			if (option.getValue()) text = disable(text, option.getKey());
		}
		return text;
	}

	// "group.name" only matches the name when it is the first thing inside that group
	static String disable(String text, String option) {
		int dot = option.indexOf('.');
		if (dot > 0) {
			String group = Pattern.quote(option.substring(0, dot)), name = Pattern.quote(option.substring(dot + 1));
			return text.replaceAll("(\"" + group + "\"\\s*:\\s*\\{\\s*\"" + name + "\"\\s*:\\s*)true\\b", "$1false");
		}
		String property = "(?m)(^\\h*|[{,]\\h*)(\"?" + Pattern.quote(option) + "\"?\\h*:\\h*)true\\b";
		return text.replaceAll(property, "$1$2false");
	}

	private static void edit(Path file, UnaryOperator<String> edit) {
		if (!Files.exists(file)) return;
		try {
			String before = Files.readString(file, StandardCharsets.UTF_8);
			String after = edit.apply(before);
			if (after.equals(before)) return;
			Path backup = file.resolveSibling(file.getFileName() + ".crashcushion-backup");
			if (!Files.exists(backup)) Files.copy(file, backup);
			Files.writeString(file, after, StandardCharsets.UTF_8);
			CrashCushion.LOGGER.info("Turned off overlapping options in {}", file.getFileName());
		} catch (IOException e) {
			CrashCushion.LOGGER.warn("Couldn't edit {}", file, e);
		}
	}
}
