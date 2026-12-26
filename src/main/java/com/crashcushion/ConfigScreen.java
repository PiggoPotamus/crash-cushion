package com.crashcushion;

import net.minecraft.client.resources.language.I18n;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

// Settings screen built from the @Entry fields in Config. One tab per category.
public class ConfigScreen extends Screen {
	private static final int ROW = 24;
	private int top;

	private final @Nullable Screen parent;
	private final List<String> categories = new ArrayList<>();
	private String category;
	private final List<Row> rows = new ArrayList<>();
	private double scroll;
	private boolean presets;
	private boolean confirmReset;

	private record Row(StringWidget label, AbstractWidget widget) {}

	public ConfigScreen(@Nullable Screen parent) {
		super(Component.literal("Crash Cushion"));
		this.parent = parent;
		Set<String> seen = new LinkedHashSet<>();
		for (Field field : Config.entries()) {
			seen.add(field.getAnnotation(Config.Entry.class).category());
		}
		categories.addAll(seen);
		category = categories.getFirst();
	}

	@Override
	protected void init() {
		rows.clear();
		if (presets || confirmReset) {
			showChoices();
			return;
		}

		// Keep wrapped rows balanced instead of leaving a single tab on its own.
		int available = Math.clamp((width - 16) / 74, 1, categories.size());
		int columns = Math.ceilDiv(categories.size(), Math.ceilDiv(categories.size(), available));
		int tabWidth = Math.min(90, (width - 16) / columns);
		int tabRows = Math.ceilDiv(categories.size(), columns);
		top = 30 + tabRows * 22;
		for (int i = 0; i < categories.size(); i++) {
			String name = categories.get(i);
			int column = i % columns;
			int inRow = Math.min(columns, categories.size() - i + column);
			int tabX = (width - tabWidth * inRow) / 2 + column * tabWidth;
			Button tab = Button.builder(Component.translatable("crashcushion.tab." + name), b -> {
				category = name;
				scroll = 0;
				rebuildWidgets();
			}).bounds(tabX, 24 + 22 * (i / columns), tabWidth - 2, 20).build();
			tab.active = !name.equals(category);
			if (font.width(tab.getMessage()) > tabWidth - 10) tab.setTooltip(Tooltip.create(tab.getMessage()));
			addRenderableWidget(tab);
		}

		int widgetX = Math.min(width - 108, width / 2 + 56);
		for (Field field : Config.entries()) {
			Config.Entry entry = field.getAnnotation(Config.Entry.class);
			if (!entry.category().equals(category)) continue;
			if (field.getName().equals("chunkBanFix") && FabricLoader.getInstance().isModLoaded("packetfixer")) continue;

			String key = "crashcushion.option." + field.getName();
			String label = I18n.get(key);
			AbstractWidget widget;
			if (field.getType() == boolean.class) {
				widget = Button.builder(boolLabel(field), b -> {
					Config.set(field, String.valueOf(!Boolean.parseBoolean(Config.get(field))));
					b.setMessage(boolLabel(field));
				}).bounds(widgetX, 0, 100, 20).build();
			} else if (field.getType() == Config.HudPosition.class) {
				widget = Button.builder(Component.translatable("crashcushion.position." + Config.hudPosition.name()), b -> {
					Config.hudPosition = Config.hudPosition.next();
					b.setMessage(Component.translatable("crashcushion.position." + Config.hudPosition.name()));
				}).bounds(widgetX, 0, 100, 20).build();
			} else {
				EditBox box = new EditBox(font, widgetX + 1, 0, 98, 18, Component.literal(label));
				box.setMaxLength(24);
				box.setValue(Config.get(field));
				box.setResponder(value -> box.setTextColor(Config.set(field, value) ? 0xFFE0E0E0 : 0xFFFF5555));
				widget = box;
			}
			Tooltip tooltip = optionTooltip(field, entry, key, label);
			widget.setTooltip(tooltip);
			addRenderableWidget(widget);

			int right = widgetX - 8;
			int maxWidth = right - 10;
			if (font.width(label) > maxWidth) {
				label = font.plainSubstrByWidth(label, maxWidth - font.width("...")) + "...";
			}
			int labelWidth = font.width(label);
			StringWidget caption = new StringWidget(right - labelWidth, 0, labelWidth, 20, Component.literal(label), font);
			caption.setTooltip(tooltip);
			addRenderableWidget(caption);
			rows.add(new Row(caption, widget));
		}

		int x = width / 2 - 148;
		addRenderableWidget(Button.builder(Component.translatable("crashcushion.presets"), b -> {
			presets = true;
			rebuildWidgets();
		}).bounds(x, height - 26, 86, 20)
			.tooltip(Tooltip.create(Component.translatable("crashcushion.scale"))).build());
		addRenderableWidget(Button.builder(Component.translatable("crashcushion.reset"), b -> {
			confirmReset = true;
			rebuildWidgets();
		}).bounds(x + 90, height - 26, 120, 20)
			.tooltip(Tooltip.create(Component.translatable("crashcushion.confirm"))).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
			.bounds(x + 214, height - 26, 82, 20).build());
		scroll = Math.clamp(scroll, 0, maxScroll());
		layoutRows();
	}

	private void showChoices() {
		top = 62;
		int x = width / 2 - 100;
		int y = Math.max(top, height / 2 - 44);
		if (presets) {
			for (Config.Preset preset : Config.Preset.values()) {
				addRenderableWidget(Button.builder(Component.translatable("crashcushion.preset." + preset.name()), b -> {
					preset.apply();
					backToSettings();
				}).bounds(x, y, 200, 20)
					.tooltip(Tooltip.create(Component.translatable("crashcushion.preset." + preset.name() + ".help"))).build());
				y += 23;
			}
		} else {
			addRenderableWidget(Button.builder(Component.translatable("crashcushion.restore"), b -> {
				Config.restoreDefaults();
				backToSettings();
			}).bounds(x, y, 200, 20).build());
			y += 23;
		}
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> backToSettings())
			.bounds(x, y, 200, 20).build());
	}

	private void backToSettings() {
		presets = false;
		confirmReset = false;
		rebuildWidgets();
	}

	private static Tooltip optionTooltip(Field field, Config.Entry entry, String key, String label) {
		var text = Component.empty().append(Component.literal(label).withStyle(ChatFormatting.GOLD))
			.append("\n").append(Component.translatable(key + ".help"));
		String value = Config.DEFAULTS.get(field.getName());
		if (field.getType() == Config.HudPosition.class) {
			value = I18n.get("crashcushion.position." + value);
		} else if (field.getType() == boolean.class) {
			value = I18n.get(Boolean.parseBoolean(value) ? "crashcushion.on" : "crashcushion.off");
		} else {
			Component bounds = entry.max() == Integer.MAX_VALUE
				? Component.translatable("crashcushion.minimum", (int) entry.min())
				: Component.translatable("crashcushion.range", (int) entry.min(), (int) entry.max());
			text.append("\n").append(bounds.copy().withStyle(ChatFormatting.GRAY));
		}
		text.append("\n").append(Component.translatable("crashcushion.default", value).withStyle(ChatFormatting.AQUA));
		if (Config.Preset.affects(field)) {
			text.append("\n").append(Component.translatable("crashcushion.affected").withStyle(ChatFormatting.GRAY));
		}
		return Tooltip.create(text);
	}

	private static Component boolLabel(Field field) {
		return Boolean.parseBoolean(Config.get(field))
			? Component.translatable("crashcushion.on").withStyle(ChatFormatting.GREEN)
			: Component.translatable("crashcushion.off").withStyle(ChatFormatting.RED);
	}

	private int bottom() {
		return height - 36;
	}

	private double maxScroll() {
		return Math.max(0, rows.size() * ROW - (bottom() - top));
	}

	private void layoutRows() {
		int y = top - (int) scroll;
		for (Row row : rows) {
			boolean box = row.widget() instanceof EditBox;
			row.widget().setY(y + (box ? 1 : 0));
			row.label().setY(y);
			boolean visible = y >= top - 2 && y + 20 <= bottom();
			row.widget().visible = visible;
			row.label().visible = visible;
			y += ROW;
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		scroll = Math.clamp(scroll - scrollY * ROW, 0, maxScroll());
		layoutRows();
		return true;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.centeredText(font, title, width / 2, 8, 0xFFFFFFFF);
		if (presets || confirmReset) {
			Component message = Component.translatable(presets ? "crashcushion.scale" : "crashcushion.confirm");
			graphics.centeredText(font, message, width / 2, 28, 0xFFDDDDDD);
			if (presets) {
				Component preset = Component.translatable("crashcushion.preset." + Config.Preset.current());
				graphics.centeredText(font, Component.translatable("crashcushion.current", preset), width / 2, 43, 0xFFFFFFFF);
			}
			return;
		}
		if (maxScroll() > 0) {
			graphics.centeredText(font, Component.translatable("crashcushion.scroll"), width / 2, bottom() + 1, 0xFFDDDDDD);
		}
	}

	@Override
	public void onClose() {
		if (presets || confirmReset) {
			backToSettings();
			return;
		}
		Config.save();
		minecraft.gui.setScreen(parent);
	}
}
