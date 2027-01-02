package com.crashcushion.displaytext;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/**
 * Obfuscated text picks other letters every frame, so all letters of the font count. Vanilla's are small,
 * but a resource pack can add ones of any size.
 */
final class VanillaFont {
	/** more than any vanilla letter reaches past its own space, with bold, italic and a shadow */
	static final float OVERHANG = 16;
	private static final List<String> FILES = List.of("default", "uniform", "include/default", "include/space", "include/unifont");

	private static int checkedVersion = -1;
	private static boolean unchanged;

	private VanillaFont() {}

	static boolean usedBy(FormattedCharSequence line) {
		return isUnchanged() && line.accept((position, style, codepoint) -> {
			if (!(style.getFont() instanceof FontDescription.Resource font)) {
				return true; // sprites and player heads are always 8x8
			}
			String path = font.id().getPath();
			return font.id().getNamespace().equals("minecraft") && (path.equals("default") || path.equals("uniform"));
		});
	}

	private static boolean isUnchanged() {
		if (checkedVersion != FontVersion.current) {
			checkedVersion = FontVersion.current;
			var resources = Minecraft.getInstance().getResourceManager();
			unchanged = FILES.stream()
				.flatMap(file -> resources.getResourceStack(Identifier.withDefaultNamespace("font/" + file + ".json")).stream())
					.allMatch(resource -> resource.sourcePackId().equals("vanilla"));
		}
		return unchanged;
	}
}
