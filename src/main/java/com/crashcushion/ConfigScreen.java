package com.crashcushion;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.resources.language.I18n;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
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
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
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
	private boolean advanced;
	private boolean changed; // something has to be saved
	private boolean byPlayer; // handling a key or a click
	private @Nullable EditBox search; // stays the same one, so you can keep typing

	// a caption is a row with only a label
	private record Row(StringWidget label, String name, @Nullable AbstractWidget widget, @Nullable Field field) {}

	// Only counts once you're done typing. Half a number is a different one, and it would be used right away.
	// So if something else closes the screen, the old number stays.
	private final class NumberBox extends EditBox {
		private final Field field;
		private boolean typed;

		NumberBox(Field field, int x, Component label) {
			super(ConfigScreen.this.font, x, 0, 98, 18, label);
			this.field = field;
			setMaxLength(24);
			setResponder(value -> {
				typed = true;
				color();
			});
			show();
		}

		private String number() {
			String value = getValue().trim();
			return field.getType() == int.class ? value.replace(",", "") : value;
		}

		boolean wrong() {
			return typed && !Config.allows(field, number());
		}

		// what it's set to now, without anything that was typed
		void show() {
			setValue(plain(Config.get(field)));
			typed = false;
			color();
		}

		void finish() {
			if (!typed) return;
			if (Config.set(field, number())) changed = true;
			show();
			refreshRows();
		}

		void color() {
			setTextColor(wrong() ? 0xFFFF5555 : tooLate(field) ? 0xFFFFFF55 : 0xFFE0E0E0);
		}

		@Override
		public void setFocused(boolean focused) {
			super.setFocused(focused);
			if (focused) return;
			if (byPlayer) finish();
			else show();
		}
	}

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

	public ConfigScreen(@Nullable Screen parent, String category) {
		this(parent);
		this.category = category;
	}

	@Override
	protected void init() {
		if (byPlayer) finishTyping();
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
				if (search != null) search.setValue("");
				rebuildWidgets();
			}).bounds(tabX, 24 + 22 * (i / columns), tabWidth - 2, 20).build();
			tab.active = searching() || !name.equals(category);
			if (font.width(tab.getMessage()) > tabWidth - 10) tab.setTooltip(Tooltip.create(tab.getMessage()));
			addRenderableWidget(tab);
		}

		// Next to the title, the bottom row has no space left for long translations.
		Button more = Button.builder(advancedLabel(), b -> {
			advanced = !advanced;
			rebuildWidgets();
		}).bounds(width - 108, 3, 100, 18).tooltip(advancedTooltip()).build();
		more.active = !searching(); // a search finds those too
		addRenderableWidget(more);
		addSearch();

		if (searching()) {
			for (String tab : categories) addRows(fields(tab), Component.translatable("crashcushion.tab." + tab));
		} else {
			List<Field> all = fields(category);
			addRows(all.stream().filter(field -> !isAdvanced(field)).toList(), null);
			if (advanced) addRows(all.stream().filter(ConfigScreen::isAdvanced).toList(), Component.translatable("crashcushion.advanced"));
		}
		refreshRows();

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

	private void addSearch() {
		int boxWidth = Math.min(140, (width - font.width(title)) / 2 - 16);
		if (search == null) {
			search = new EditBox(font, 8, 3, boxWidth, 18, Component.translatable("gui.recipebook.search_hint"));
			search.setHint(Component.translatable("gui.recipebook.search_hint").withStyle(ChatFormatting.GRAY));
			search.setResponder(text -> {
				scroll = 0;
				rebuildWidgets();
				setFocused(search);
			});
		}
		search.setWidth(boxWidth);
		addRenderableWidget(search);
	}

	private boolean searching() {
		return search != null && !search.getValue().isBlank();
	}

	// every word has to be in the name, the help, the tab or the hidden words
	private boolean found(Field field, Config.Entry entry) {
		String key = "crashcushion.option." + field.getName();
		String text = (I18n.get(key) + " " + I18n.get(key + ".help") + " " + I18n.get("crashcushion.tab." + entry.category()));
		for (String more : entry.words()) text += " " + I18n.get("crashcushion.words." + more);
		text = text.toLowerCase(Locale.ROOT);
		for (String word : search.getValue().toLowerCase(Locale.ROOT).trim().split("\\s+")) {
			if (!text.contains(word)) return false;
		}
		return true;
	}

	private static boolean isAdvanced(Field field) {
		return field.getAnnotation(Config.Entry.class).advanced();
	}

	private List<Field> fields(String tab) {
		List<Field> list = new ArrayList<>();
		for (Field field : Config.entries()) {
			Config.Entry entry = field.getAnnotation(Config.Entry.class);
			if (!entry.category().equals(tab) || searching() && !found(field, entry)) continue;
			if (field.getName().equals("chunkBanFix") && FabricLoader.getInstance().isModLoaded("packetfixer")) continue;
			list.add(field);
		}
		return list;
	}

	private void addRows(List<Field> fields, @Nullable Component caption) {
		if (fields.isEmpty()) return;
		if (caption != null) addCaption(caption);
		int widgetX = Math.min(width - 108, width / 2 + 56);
		for (Field field : fields) {
			String label = I18n.get("crashcushion.option." + field.getName());
			AbstractWidget widget;
			if (field.getType() == boolean.class) {
				widget = Button.builder(value(field), b -> {
					Config.set(field, String.valueOf(!Boolean.parseBoolean(Config.get(field))));
					changed(b, field);
				}).bounds(widgetX, 0, 100, 20).build();
			} else if (field.getType() == Config.HudPosition.class) {
				widget = Button.builder(value(field), b -> {
					Config.hudPosition = Config.hudPosition.next();
					changed(b, field);
				}).bounds(widgetX, 0, 100, 20).build();
			} else {
				widget = new NumberBox(field, widgetX + 1, Component.literal(label));
			}
			addRenderableWidget(widget);

			int right = widgetX - 8;
			int maxWidth = right - 10;
			if (font.width(label) > maxWidth) {
				label = font.plainSubstrByWidth(label, maxWidth - font.width("...")) + "...";
			}
			int labelWidth = font.width(label);
			StringWidget name = new StringWidget(right - labelWidth, 0, labelWidth, 20, Component.literal(label), font);
			addRenderableWidget(name);
			rows.add(new Row(name, label, widget, field));
		}
	}

	private void addCaption(Component caption) {
		Component text = caption.copy().withStyle(ChatFormatting.GRAY);
		int textWidth = font.width(text);
		StringWidget label = new StringWidget((width - textWidth) / 2, 0, textWidth, 20, text, font);
		addRenderableWidget(label);
		rows.add(new Row(label, "", null, null));
	}

	private void changed(AbstractWidget button, Field field) {
		changed = true;
		button.setMessage(value(field));
		refreshRows();
	}

	// One setting can switch off others, so this looks at all of them.
	private void refreshRows() {
		for (Row row : rows) {
			if (row.field() == null || row.widget() == null) continue;
			boolean works = Config.offSwitch(row.field()) == null;
			row.widget().active = works;
			if (row.widget() instanceof NumberBox box) {
				box.setEditable(works);
				box.color();
			}
			ChatFormatting color = !works ? ChatFormatting.DARK_GRAY : Config.isDefault(row.field()) ? ChatFormatting.WHITE : ChatFormatting.YELLOW;
			row.label().setMessage(Component.literal(row.name()).withStyle(color));
			Tooltip tooltip = optionTooltip(row.field());
			row.label().setTooltip(tooltip);
			row.widget().setTooltip(tooltip);
		}
	}

	private void finishTyping() {
		for (Row row : List.copyOf(rows)) {
			if (row.widget() instanceof NumberBox box) box.finish();
		}
	}

	private static boolean tooLate(Field field) {
		return field.getName().equals("recoverSeconds") && Config.recoversTooLate();
	}

	private int changedAdvanced() {
		int changed = 0;
		for (Field field : Config.entries()) {
			Config.Entry entry = field.getAnnotation(Config.Entry.class);
			if (entry.advanced() && entry.category().equals(category)
				&& !Config.isDefault(field)) changed++;
		}
		return changed;
	}

	private Component advancedLabel() {
		var label = Component.translatable("crashcushion.advanced.toggle",
			Component.translatable(advanced ? "crashcushion.on" : "crashcushion.off"));
		return !advanced && changedAdvanced() > 0 ? label.withStyle(ChatFormatting.YELLOW) : label;
	}

	private Tooltip advancedTooltip() {
		var text = Component.translatable("crashcushion.advanced.help");
		int changed = advanced ? 0 : changedAdvanced();
		if (changed > 0) {
			text.append("\n").append(Component.translatable("crashcushion.advanced.changed", changed).withStyle(ChatFormatting.YELLOW));
		}
		return Tooltip.create(text);
	}

	private void showChoices() {
		top = 62;
		int x = width / 2 - 100;
		int y = Math.max(top, height / 2 - 60);
		if (presets) {
			for (Config.Preset preset : Config.Preset.values()) {
				String key = "crashcushion.preset." + preset.name();
				addRenderableWidget(Button.builder(Component.translatable(key), b -> {
					preset.apply();
					changed = true;
					backToSettings();
				}).bounds(x, y, 200, 20)
					.tooltip(Tooltip.create(Component.translatable(key + ".help"))).build());
				Component line = Component.translatable(key + ".short").withStyle(ChatFormatting.GRAY);
				int lineWidth = font.width(line);
				addRenderableWidget(new StringWidget((width - lineWidth) / 2, y + 22, lineWidth, 9, line, font));
				y += 37;
			}
		} else {
			addRenderableWidget(Button.builder(Component.translatable("crashcushion.restore"), b -> {
				Config.restoreDefaults();
				changed = true;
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

	private static Tooltip optionTooltip(Field field) {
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
			text.append("\n").append(Component.translatable("crashcushion.needs", Component.translatable("crashcushion.option." + off.getName())).withStyle(ChatFormatting.RED));
		}
		if (tooLate(field)) {
			text.append("\n").append(Component.translatable("crashcushion.too_late", Config.freezeWatchdogSeconds).withStyle(ChatFormatting.YELLOW));
		}
		if (!Config.isDefault(field)) {
			text.append("\n").append(Component.translatable("crashcushion.reset_one").withStyle(ChatFormatting.YELLOW));
		}
		return Tooltip.create(text);
	}

	private static Component value(Field field) {
		if (field.getType() == Config.HudPosition.class) return Component.translatable("crashcushion.position." + Config.get(field));
		return Boolean.parseBoolean(Config.get(field))
			? Component.translatable("crashcushion.on").withStyle(ChatFormatting.GREEN)
			: Component.translatable("crashcushion.off").withStyle(ChatFormatting.RED);
	}

	// 4000.0 looks odd
	private static String plain(String number) {
		return number.endsWith(".0") ? number.substring(0, number.length() - 2) : number;
	}

	private static String pretty(String number) {
		String plain = plain(number);
		return plain.contains(".") || plain.contains("E") ? plain : pretty(Long.parseLong(plain));
	}

	private static String pretty(double number) {
		return String.format(Locale.ROOT, "%,d", (long) number);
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
			boolean visible = y >= top - 2 && y + 20 <= bottom();
			row.label().setY(y);
			row.label().visible = visible;
			if (row.widget() != null) {
				row.widget().setY(row.widget() instanceof EditBox ? y + 1 : y);
				row.widget().visible = visible;
			}
			y += ROW;
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		scrollTo(scroll - scrollY * ROW);
		return true;
	}

	private void scrollTo(double to) {
		scroll = Math.clamp(to, 0, maxScroll());
		layoutRows();
	}

	// what you were typing stays, but doesn't count yet
	@Override
	public void resize(int width, int height) {
		NumberBox typing = getFocused() instanceof NumberBox box && box.typed ? box : null;
		String text = typing == null ? "" : typing.getValue();
		super.resize(width, height);
		if (typing == null) return;
		for (Row row : rows) {
			if (!(row.widget() instanceof NumberBox box) || !box.field.equals(typing.field)) continue;
			setFocused(box);
			box.setValue(text);
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		byPlayer = true;
		try {
			return key(event);
		} finally {
			byPlayer = false;
		}
	}

	private boolean key(KeyEvent event) {
		if (event.isConfirmation() && getFocused() instanceof NumberBox box) {
			box.finish();
			return true;
		}
		if (event.key() == InputConstants.KEY_PAGEUP || event.key() == InputConstants.KEY_PAGEDOWN) {
			int page = Math.max(ROW, (bottom() - top) / ROW * ROW - ROW);
			scrollTo(event.key() == InputConstants.KEY_PAGEUP ? scroll - page : scroll + page);
			return true;
		}
		// rows outside the list can't get the focus, so bring the next one in first
		if (event.isCycleFocus() || event.isUp() || event.isDown()) showNext(event.isUp() || event.isCycleFocus() && event.hasShiftDown());
		return super.keyPressed(event);
	}

	private void showNext(boolean up) {
		int row = 0;
		while (row < rows.size() && (rows.get(row).widget() == null || rows.get(row).widget() != getFocused())) row++;
		if (row == rows.size()) return;
		int step = up ? -1 : 1;
		do row += step;
		while (row >= 0 && row < rows.size() && (rows.get(row).widget() == null || !rows.get(row).widget().active));
		if (row < 0 || row >= rows.size()) return;
		int y = row * ROW;
		if (y < scroll) scrollTo(y);
		else if (y + ROW > scroll + bottom() - top) scrollTo(y + ROW - (bottom() - top));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		byPlayer = true;
		try {
			return click(event, doubleClick);
		} finally {
			byPlayer = false;
		}
	}

	// right click: back to the default
	private boolean click(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && event.y() >= top && event.y() < bottom()) {
			int index = (int) (event.y() - top + (int) scroll) / ROW;
			Row row = index < rows.size() ? rows.get(index) : null;
			if (row != null && row.field() != null && row.widget() != null && event.x() >= row.label().getX()
				&& event.x() < row.widget().getX() + row.widget().getWidth()) {
				Config.set(row.field(), Config.DEFAULTS.get(row.field().getName()));
				changed = true;
				if (row.widget() instanceof NumberBox box) box.show();
				else row.widget().setMessage(value(row.field()));
				refreshRows();
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	// under the list: what's wrong with the number, or that there is more
	private @Nullable Component hint() {
		if (getFocused() instanceof NumberBox box) {
			if (box.wrong()) {
				Config.Entry entry = box.field.getAnnotation(Config.Entry.class);
				String now = pretty(Config.get(box.field));
				// without a maximum of its own it still has to fit in a number
				Component why = entry.max() == Integer.MAX_VALUE && box.number().length() < 10
					? Component.translatable("crashcushion.invalid.minimum", pretty(entry.min()), now)
					: Component.translatable("crashcushion.invalid.range", pretty(entry.min()), pretty(entry.max()), now);
				return why.copy().withStyle(ChatFormatting.RED);
			}
			if (tooLate(box.field)) return Component.translatable("crashcushion.too_late", Config.freezeWatchdogSeconds).withStyle(ChatFormatting.YELLOW);
		}
		return scroll < maxScroll() ? Component.translatable("crashcushion.scroll") : null;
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
		if (searching() && rows.isEmpty()) {
			graphics.centeredText(font, Component.translatable("crashcushion.search.none"), width / 2, top + 12, 0xFFDDDDDD);
		}
		Component hint = hint();
		if (hint != null) graphics.centeredText(font, hint, width / 2, bottom() + 1, 0xFFDDDDDD);
	}

	@Override
	public void onClose() {
		if (presets || confirmReset) {
			backToSettings();
			return;
		}
		finishTyping();
		minecraft.gui.setScreen(parent);
	}

	// also when a server closes this screen
	@Override
	public void removed() {
		if (changed) Config.save();
		changed = false;
		super.removed();
	}
}
