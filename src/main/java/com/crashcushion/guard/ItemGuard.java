package com.crashcushion.guard;

import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Arrays;
import java.util.stream.Stream;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.level.block.entity.PotDecorations;
import org.joml.Matrix4f;

// Everything that shows items shares this. A cobweb has 260 sides and a full stack is drawn five times.
public final class ItemGuard {
	public interface Sides {
		int crashcushion$sides();
	}

	private static final int MAX_SIDES = 1_000_000; // about 3000 normal full stacks
	public static final int MAX_LAYERS = 1024; // in one item
	private static final NearestBudget SIDES = new NearestBudget();

	private ItemGuard() {}

	public static void newFrame() {
		SIDES.newFrame(MAX_SIDES);
		newPass();
	}

	public static void newPass() {
		SIDES.newPass();
	}

	public static boolean draw(PoseStack pose, int sides) {
		if (sides > MAX_SIDES && Config.vanillaCrashFixes) return false; // one item, also in your hand
		if (!DrawPass.world() || !Config.entityGuard && !Config.blockEntityGuard) return true;
		Matrix4f at = pose.last().pose();
		if (SIDES.drawStrict(at.m30() * at.m30() + at.m31() * at.m31() + at.m32() * at.m32(), sides)) return true;
		Alert.ITEMS.hit();
		return false;
	}

	// Slots remember pictures of items by what's in them, and compare all of it a few times a frame.
	// For a shield that's everything the item has, so only take what's drawn. A pot has four whole items.
	public static Object icon(SpecialModelRenderer<?> renderer, Object argument) {
		if (!Config.vanillaCrashFixes) return argument;
		if (renderer instanceof ShieldSpecialRenderer && argument instanceof DataComponentMap item) return Arrays.asList(item.get(DataComponents.BASE_COLOR), item.get(DataComponents.BANNER_PATTERNS));
		if (argument instanceof PotDecorations pot) return Stream.of(pot.front(), pot.back(), pot.left(), pot.right()).map(side -> side.map(item -> item.get(DataComponents.PROVIDES_POTTERY_PATTERN))).toList();
		return argument;
	}

	// The texture of a trim is looked up with the whole trim, also its description, for each piece of armor every frame.
	// Ones from the registry are quick, but an item can bring its own.
	public static ArmorTrim withoutDescription(ArmorTrim trim, ResourceKey<EquipmentAsset> armor) {
		Holder<TrimMaterial> material = trim.material();
		Holder<TrimPattern> pattern = trim.pattern();
		boolean ownMaterial = material.kind() == Holder.Kind.DIRECT, ownPattern = pattern.kind() == Holder.Kind.DIRECT;
		if (!ownMaterial && !ownPattern || !Config.vanillaCrashFixes) return trim;
		if (ownMaterial) material = Holder.direct(new TrimMaterial(material.value().paletteId(), CommonComponents.EMPTY));
		if (ownPattern) pattern = Holder.direct(new TrimPattern(pattern.value().assetId(), CommonComponents.EMPTY, pattern.value().decal()));
		return new ArmorTrim(material, pattern);
	}
}
