package com.crashcushion.guard.item;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.DrawPass;
import com.crashcushion.guard.NearestBudget;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Arrays;
import java.util.stream.Stream;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.level.block.entity.PotDecorations;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

// Everything that shows items shares this. A cobweb has 260 sides and a full stack is drawn five times.
public final class ItemGuard {
	private static final int MAX_SIDES = 1_000_000; // about 3000 normal full stacks
	public static final int MAX_LAYERS = 1024; // in one item
	public static final int MAX_COLORS = 256; // mixed for one potion or firework star
	public static final int MAX_TOOLTIP_LINES = 1024; // 16 parts in a line count as one more, 256 lines of colorful lore still fit
	private static final NearestBudget SIDES = new NearestBudget();
	private static final float MAX_REACH = 512;
	private static @Nullable Item banner; // any will do

	public interface Sides {
		int crashcushion$sides();
	}

	// thrown to get out of the loop that makes the lines
	public static final class TooltipFull extends RuntimeException {
		public static final TooltipFull STOP = new TooltipFull();

		private TooltipFull() {
			super("tooltip is full", null, false, false);
		}
	}

	private ItemGuard() {}

	public static void newFrame() {
		SIDES.newFrame(MAX_SIDES);
		newPass();
	}

	public static void newPass() {
		SIDES.newPass();
	}

	public static boolean draw(PoseStack pose, int sides) {
		if (sides > MAX_SIDES && Config.itemFixes) return false; // one item, also in your hand
		if (!DrawPass.world() || !Config.entityGuard && !Config.blockEntityGuard) return true;
		Matrix4f at = pose.last().pose();
		if (SIDES.drawStrict(at.m30() * at.m30() + at.m31() * at.m31() + at.m32() * at.m32(), sides)) return true;
		Alert.ITEMS.hit(Why.ITEMS_DRAWN);
		return false;
	}

	// Slots remember pictures of items by what's in them, and compare all of it a few times a frame.
	// For a shield that's everything the item has, so only take what's drawn. A pot has four whole items.
	public static Object icon(SpecialModelRenderer<?> renderer, Object argument) {
		if (!Config.itemFixes) return argument;
		if (renderer instanceof ShieldSpecialRenderer && argument instanceof DataComponentMap item) {
			return Arrays.asList(item.get(DataComponents.BASE_COLOR), item.get(DataComponents.BANNER_PATTERNS));
		}
		if (argument instanceof PotDecorations pot) return Stream.of(pot.front(), pot.back(), pot.left(), pot.right()).map(side -> side.map(item -> item.get(DataComponents.PROVIDES_POTTERY_PATTERN))).toList();
		return argument;
	}

	// The texture of a trim is looked up with the whole trim, also its description, for each piece of armor every frame.
	// Ones from the registry are quick, but an item can bring its own.
	public static ArmorTrim withoutDescription(ArmorTrim trim, ResourceKey<EquipmentAsset> armor) {
		Holder<TrimMaterial> material = trim.material();
		Holder<TrimPattern> pattern = trim.pattern();
		boolean ownMaterial = material.kind() == Holder.Kind.DIRECT, ownPattern = pattern.kind() == Holder.Kind.DIRECT;
		if (!ownMaterial && !ownPattern || !Config.itemFixes) return trim;
		if (ownMaterial) material = Holder.direct(new TrimMaterial(material.value().paletteId(), CommonComponents.EMPTY));
		if (ownPattern) {
			TrimPattern own = pattern.value();
			pattern = Holder.direct(new TrimPattern(own.assetId(), CommonComponents.EMPTY, own.decal()));
		}
		return new ArmorTrim(material, pattern);
	}

	public static float limitReach(float blocks) {
		if (!Config.itemFixes) return blocks;
		return Float.isNaN(blocks) ? 0 : Math.clamp(blocks, 0, MAX_REACH);
	}

	public static Item bannerFor(Item item) {
		if (!Config.itemFixes || item instanceof BannerItem) return item;
		if (banner == null) banner = BuiltInRegistries.ITEM.stream().filter(other -> other instanceof BannerItem).findFirst().orElse(null);
		return banner == null ? item : banner;
	}
}
