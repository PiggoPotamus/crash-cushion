package com.crashcushion;

import java.util.ArrayDeque;
import java.util.List;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ItemLore;
import org.jspecify.annotations.Nullable;

// Bundles holding items that fail ItemStack.validateStrict (more than the max stack size,
// damageable and stackable, ...) crash vanilla clients as soon as you hover them.
public class BadBundles {
	private static final Component WARNING = Component.translatable("crashcushion.bundle")
		.withStyle(ChatFormatting.RED);
	private static final Component UNSAFE = Component.translatable("crashcushion.bundle.unsafe")
		.withStyle(ChatFormatting.RED);

	// wrap for ItemStackTemplate.create(): keeps invalid items instead of turning them into air
	public static ItemStack keep(ItemStackTemplate template, Function<ItemStackTemplate, ItemStack> original) {
		return Config.bundleFix && CrashCushion.onClientThread() && isInvalid(template) ? createUnchecked(template) : original.apply(template);
	}

	// same as ItemStackTemplate.create() but without throwing the item away when it's invalid
	public static ItemStack createUnchecked(ItemStackTemplate template) {
		return new ItemStack(template.item(), Math.max(1, template.count()), template.components());
	}

	public static boolean isInvalid(ItemStackTemplate template) {
		return template.count() < 1 || ItemStack.validateStrict(createUnchecked(template)).isError();
	}

	private static final int MAX_CHECKED = 4096;
	private static @Nullable Object lastBundle;
	private static @Nullable Object lastContainer;
	private static boolean lastCrashes;

	public static void clear() {
		lastBundle = lastContainer = null;
		lastCrashes = false;
	}

	// True for a bad bundle, or anything with one inside it (bundles in bundles, shulkers, ...).
	// Tooltips ask this every frame, so it remembers the last one. Its contents never change.
	public static boolean crashesVanilla(ItemInstance item) {
		Object bundle = item.get(DataComponents.BUNDLE_CONTENTS);
		Object container = item.get(DataComponents.CONTAINER);
		if (bundle == null && container == null) return false;
		if (!CrashCushion.onClientThread()) return check(item);
		if (bundle != lastBundle || container != lastContainer) {
			lastCrashes = check(item);
			lastBundle = bundle;
			lastContainer = container;
		}
		return lastCrashes;
	}

	// a list instead of calling itself, since a server can put any number of items in each other
	private static boolean check(ItemInstance outer) {
		ArrayDeque<ItemInstance> todo = new ArrayDeque<>();
		todo.add(outer);
		int checked = 0;
		while (!todo.isEmpty()) {
			ItemInstance item = todo.poll();
			BundleContents bundle = item.get(DataComponents.BUNDLE_CONTENTS);
			if (bundle != null) {
				for (ItemStackTemplate inner : bundle.items()) {
					if (++checked > MAX_CHECKED) return false;
					if (isInvalid(inner)) return true;
					todo.add(inner);
				}
			}
			ItemContainerContents container = item.get(DataComponents.CONTAINER);
			if (container != null) {
				for (ItemStackTemplate inner : container.nonEmptyItems()) {
					if (++checked > MAX_CHECKED) return false;
					todo.add(inner);
				}
			}
		}
		return false;
	}

	public static void addWarning(ItemStack stack, List<Component> lines) {
		if (!Config.bundleWarning || !crashesVanilla(stack)) {
			return;
		}

		// right after the last lore line, or under the name if there's no lore showing
		int at = Math.min(1, lines.size());
		ItemLore lore = stack.get(DataComponents.LORE);
		if (lore != null && !lore.styledLines().isEmpty()) {
			int lastLore = lines.lastIndexOf(lore.styledLines().getLast());
			if (lastLore != -1) {
				at = lastLore + 1;
			}
		}
		lines.add(at, Config.bundleFix ? WARNING : UNSAFE);
	}
}
