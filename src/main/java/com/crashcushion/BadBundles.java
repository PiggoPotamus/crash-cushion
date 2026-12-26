package com.crashcushion;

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

// Bundles holding items that fail ItemStack.validateStrict (more than the max stack size,
// damageable and stackable, ...) crash vanilla clients as soon as you hover them.
public class BadBundles {
	private static final Component WARNING = Component.translatable("crashcushion.bundle")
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

	// true for a bad bundle, or anything with one inside it (bundles in bundles, shulkers, ...)
	public static boolean crashesVanilla(ItemInstance item) {
		BundleContents bundle = item.get(DataComponents.BUNDLE_CONTENTS);
		if (bundle != null) {
			for (ItemStackTemplate inner : bundle.items()) {
				if (isInvalid(inner) || crashesVanilla(inner)) {
					return true;
				}
			}
		}

		ItemContainerContents container = item.get(DataComponents.CONTAINER);
		if (container != null) {
			for (ItemStackTemplate inner : container.nonEmptyItems()) {
				if (crashesVanilla(inner)) {
					return true;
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
		lines.add(at, WARNING);
	}
}
