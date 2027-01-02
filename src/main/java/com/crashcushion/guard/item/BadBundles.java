package com.crashcushion.guard.item;

import com.crashcushion.CrashCushion;
import com.crashcushion.config.Config;
import java.util.List;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemLore;
import org.jspecify.annotations.Nullable;

// Bundles holding items that fail ItemStack.validateStrict (more than the max stack size,
// damageable and stackable, ...) crash vanilla clients as soon as you hover them.
public final class BadBundles {
	private static final int MAX_CHECKED = 4096;
	private static final Component WARNING = Component.translatable("crashcushion.bundle")
		.withStyle(ChatFormatting.RED);
	private static final Component UNSAFE = Component.translatable("crashcushion.bundle.unsafe")
		.withStyle(ChatFormatting.RED);

	private static @Nullable Object lastBundle;
	private static boolean lastCrashes;

	private BadBundles() {}

	// wrap for ItemStackTemplate.create(): keeps invalid items instead of turning them into air
	public static ItemStack keep(ItemStackTemplate template, Function<ItemStackTemplate, ItemStack> original) {
		if (Config.itemFixes && CrashCushion.onClientThread() && isInvalid(template)) return createUnchecked(template);
		return original.apply(template);
	}

	// same as ItemStackTemplate.create() but without throwing the item away when it's invalid
	public static ItemStack createUnchecked(ItemStackTemplate template) {
		return new ItemStack(template.item(), Math.max(1, template.count()), template.components());
	}

	public static boolean isInvalid(ItemStackTemplate template) {
		return template.count() < 1 || ItemStack.validateStrict(createUnchecked(template)).isError();
	}

	public static void clear() {
		lastBundle = null;
		lastCrashes = false;
	}

	// Only for the bundle that crashes itself, not for what it's in. Tooltips ask this every frame,
	// so it remembers the last one. Its contents never change.
	public static boolean crashesVanilla(ItemInstance item) {
		BundleContents bundle = item.get(DataComponents.BUNDLE_CONTENTS);
		if (bundle == null) return false;
		if (!CrashCushion.onClientThread()) return check(bundle);
		if (bundle != lastBundle) {
			lastCrashes = check(bundle);
			lastBundle = bundle;
		}
		return lastCrashes;
	}

	private static boolean check(BundleContents bundle) {
		return bundle.items().stream().limit(MAX_CHECKED).anyMatch(BadBundles::isInvalid);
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
		lines.add(at, Config.itemFixes ? WARNING : UNSAFE);
	}
}
