package com.crashcushion.config;

import java.lang.reflect.Field;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

// What the settings screen says about a setting.
final class SettingText {
	private SettingText() {}

	static Tooltip tooltip(Field field) {
		Config.Entry entry = field.getAnnotation(Config.Entry.class);
		String key = "crashcushion.option." + field.getName();
		MutableComponent text = Component.empty().append(Component.translatable(key).withStyle(ChatFormatting.GOLD))
			.append("\n").append(Component.translatable(key + ".help"));
		String value = Config.DEFAULTS.get(field.getName());
		if (field.getType() == Config.HudPosition.class) {
			value = I18n.get("crashcushion.position." + value);
		} else if (field.getType() == boolean.class) {
			value = I18n.get(Boolean.parseBoolean(value) ? "crashcushion.on" : "crashcushion.off");
		} else {
			value = pretty(value);
			Component bounds = entry.max() == Integer.MAX_VALUE
				? Component.translatable("crashcushion.minimum", pretty(entry.min()))
				: Component.translatable("crashcushion.range", pretty(entry.min()), pretty(entry.max()));
			text.append("\n").append(bounds.copy().withStyle(ChatFormatting.GRAY));
		}
		text.append("\n").append(Component.translatable("crashcushion.default", value).withStyle(ChatFormatting.AQUA));
		if (Config.Preset.affects(field)) {
			text.append("\n").append(Component.translatable("crashcushion.affected").withStyle(ChatFormatting.GRAY));
		}
		Field off = Config.offSwitch(field);
		if (off != null) {
			Component name = Component.translatable("crashcushion.option." + off.getName());
			text.append("\n").append(Component.translatable("crashcushion.needs", name).withStyle(ChatFormatting.RED));
		}
		if (tooLate(field)) {
			text.append("\n").append(tooLateText());
		}
		if (!Config.isDefault(field)) {
			text.append("\n").append(Component.translatable("crashcushion.reset_one").withStyle(ChatFormatting.YELLOW));
		}
		return Tooltip.create(text);
	}

	static Component value(Field field) {
		if (field.getType() == Config.HudPosition.class) return Component.translatable("crashcushion.position." + Config.get(field));
		return Boolean.parseBoolean(Config.get(field))
			? Component.translatable("crashcushion.on").withStyle(ChatFormatting.GREEN)
			: Component.translatable("crashcushion.off").withStyle(ChatFormatting.RED);
	}

	// 4000.0 looks odd
	static String plain(String number) {
		return number.endsWith(".0") ? number.substring(0, number.length() - 2) : number;
	}

	static String pretty(String number) {
		String plain = plain(number);
		return plain.contains(".") || plain.contains("E") ? plain : pretty(Long.parseLong(plain));
	}

	static String pretty(double number) {
		return String.format(Locale.ROOT, "%,d", (long) number);
	}

	static Component tooLateText() {
		return Component.translatable("crashcushion.too_late", Config.freezeWatchdogSeconds).withStyle(ChatFormatting.YELLOW);
	}

	static boolean tooLate(Field field) {
		return field.getName().equals("recoverSeconds") && Config.recoversTooLate();
	}
}
