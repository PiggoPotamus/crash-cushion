package com.crashcushion.guard;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.crashcushion.TokenBucket;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.util.IdentityHashMap;
import net.minecraft.server.dialog.ButtonListDialog;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.DialogListDialog;

// Check dialog size, layout and open rate before creating a screen.
public final class DialogGuard {
	private static final int MAX_COLUMNS = 64;
	private static final int MAX_TRANSLATIONS = 256;
	private static final TokenBucket OPENED = new TokenBucket();

	private DialogGuard() {}

	public static boolean block(Dialog dialog) {
		if (!Config.dialogGuard) return false;
		boolean bad = !OPENED.tryTake(Config.dialogMaxPerSecond, Config.dialogMaxPerSecond) || isBad(dialog);
		if (bad) Alert.DIALOG.hit();
		return bad;
	}

	public static void reset() {
		OPENED.reset();
	}

	private static boolean isBad(Dialog dialog) {
		// Registry references need not be encodable with plain JsonOps. Keep the
		// typed checks above even when no context-free representation is available.
		try {
			if (!validLayout(dialog, new IdentityHashMap<>(), 0)) return true;
			var level = net.minecraft.client.Minecraft.getInstance().level;
			com.mojang.serialization.DynamicOps<JsonElement> ops = level == null
				? JsonOps.INSTANCE : level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
			var tree = Dialog.DIRECT_CODEC.encodeStart(ops, dialog).resultOrPartial();
			return tree.isPresent() && !new Cost().fits(tree.get(), false, 0);
		} catch (RuntimeException unavailable) {
			return false;
		} catch (StackOverflowError tooDeep) {
			return true;
		}
	}

	private static boolean validLayout(Dialog dialog, IdentityHashMap<Dialog, Boolean> visited, int depth) {
		if (depth > 64) return false;
		if (visited.put(dialog, true) != null) return true;
		if (dialog instanceof ButtonListDialog buttons && (buttons.columns() < 1 || buttons.columns() > MAX_COLUMNS)) return false;
		var title = dialog.common().title();
		if (TextGuard.protect(title) != title) return false;
		if (dialog instanceof DialogListDialog list) {
			for (var child : list.dialogs()) {
				if (!child.isBound() || !validLayout(child.value(), visited, depth + 1)) return false;
			}
		}
		return true;
	}

	// Walk field values directly. A command containing "translate" or a custom
	// data field named "columns" is not a translated label or a layout setting.
	private static final class Cost {
		long left = Config.dialogMaxCharacters;
		int translations = MAX_TRANSLATIONS;

		boolean fits(JsonElement node, boolean obfuscated, int depth) {
			if (--left < 0 || depth > 128) return false;
			if (node.isJsonArray()) {
				for (var item : node.getAsJsonArray()) if (!fits(item, obfuscated, depth + 1)) return false;
			} else if (node.isJsonObject()) {
				var fields = node.getAsJsonObject();
				var style = fields.get("obfuscated");
				if (style != null && style.isJsonPrimitive() && style.getAsJsonPrimitive().isBoolean()) obfuscated = style.getAsBoolean();
				for (var field : fields.entrySet()) {
					String key = field.getKey();
					left -= key.length() + 3;
					if (key.equals("translate") && field.getValue().isJsonPrimitive() && --translations < 0) return false;
					boolean styled = obfuscated && switch (key) {
						case "text", "fallback", "translate", "with", "extra" -> true;
						default -> false;
					};
					if (!fits(field.getValue(), styled, depth + 1)) return false;
				}
			} else if (node.isJsonPrimitive()) {
				left -= (long) node.getAsString().length() * (obfuscated ? Config.textObfuscatedWeight : 1);
			}
			return left >= 0;
		}
	}
}
