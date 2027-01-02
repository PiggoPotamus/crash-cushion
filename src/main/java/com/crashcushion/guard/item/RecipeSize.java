package com.crashcushion.guard.item;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.HolderSet;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.crafting.display.SlotDisplay;

// One slot of a recipe can hold a list of tags, "any fuel" and more lists. The packet for that is small,
// but the client makes an item for every entry of every one of them.
public final class RecipeSize {
	private static final int MAX_ITEMS = 65536;
	private static final int SOME = 256; // a tag or all fuels, when the real number isn't known
	private static final int MAX_RESULTS = 16; // as many as vanilla shows for a recipe with several results
	private static final int MAX_RECIPES = 65536; // vanilla has about 1500

	// only the parts of a display that can be large
	private static final ClassValue<Method[]> PARTS = new ClassValue<>() {
		@Override
		protected Method[] computeValue(Class<?> type) {
			if (!type.isRecord()) return new Method[0];
			return Arrays.stream(type.getRecordComponents())
				.filter(part -> SlotDisplay.class.isAssignableFrom(part.getType()) || List.class.isAssignableFrom(part.getType())
					|| HolderSet.class.isAssignableFrom(part.getType()) || TagKey.class.isAssignableFrom(part.getType()))
				.map(part -> {
					part.getAccessor().setAccessible(true);
					return part.getAccessor();
				}).toArray(Method[]::new);
		}
	};

	private RecipeSize() {}

	public static boolean tooLarge(SlotDisplay display) {
		if (!Config.recipeFixes || count(display) <= MAX_ITEMS) return false;
		Alert.PACKET.hit(Why.RECIPES);
		return true;
	}

	// stops once it's over the limit
	private static long count(SlotDisplay display) {
		Method[] own = PARTS.get(display.getClass());
		if (own.length == 0) return 1;
		long items = 0;
		ArrayDeque<Object> left = new ArrayDeque<>();
		left.add(display);
		while (!left.isEmpty() && items <= MAX_ITEMS) {
			Object next = left.removeLast();
			items++;
			switch (next) {
				case List<?> list -> {
					if (list.size() > MAX_ITEMS) return list.size();
					left.addAll(list);
				}
				case HolderSet<?> set -> items += set.size();
				case TagKey<?> tag -> items += SOME;
				default -> {
					if (next instanceof SlotDisplay && !next.getClass().isRecord()) items += next == SlotDisplay.Empty.INSTANCE ? 0 : SOME;
					try {
						for (Method part : PARTS.get(next.getClass())) {
							Object value = part.invoke(next);
							if (value != null) left.add(value); // from other mods
						}
					} catch (ReflectiveOperationException e) {
						return 1; // not one of the game's
					}
				}
			}
		}
		return items;
	}

	// These are all kept in the search index
	public static <T> List<T> limitResults(List<T> results) {
		return Config.recipeFixes && results.size() > MAX_RESULTS ? List.copyOf(results.subList(0, MAX_RESULTS)) : results;
	}

	public static boolean tooManyRecipes(int known) {
		if (!Config.recipeFixes || known < MAX_RECIPES) return false;
		Alert.PACKET.hit(Why.RECIPES);
		return true;
	}
}
