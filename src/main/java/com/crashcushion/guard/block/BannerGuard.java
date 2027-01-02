package com.crashcushion.guard.block;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import java.util.List;
import net.minecraft.client.renderer.entity.state.ItemClusterRenderState;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

// The game draws the first 16 layers of a banner, but goes through all of them for items. This only keeps the 16.
public final class BannerGuard {
	public static final int DRAWN = 16;

	private static int blockLayersLeft = Integer.MAX_VALUE;
	private static int itemLayersLeft = Integer.MAX_VALUE;

	private BannerGuard() {}

	// the first 16 layers, remembered on the full list it was cut from
	public interface Trimmed {
		BannerPatternLayers crashcushion$trimmed();

		void crashcushion$setTrimmed(BannerPatternLayers layers);
	}

	public static void newPass() {
		blockLayersLeft = itemLayersLeft = Config.bannerGuard ? Config.bannerLayersPerFrame : Integer.MAX_VALUE;
	}

	private static BannerPatternLayers trim(BannerPatternLayers layers) {
		if (layers.layers().size() <= DRAWN) return layers;
		Trimmed cache = (Trimmed) (Object) layers;
		BannerPatternLayers trimmed = cache.crashcushion$trimmed();
		if (trimmed == null) {
			trimmed = new BannerPatternLayers(List.copyOf(layers.layers().subList(0, DRAWN)));
			cache.crashcushion$setTrimmed(trimmed);
		}
		return trimmed;
	}

	private static BannerPatternLayers overBudget() {
		Alert.BANNER.hit(Why.BANNERS);
		return BannerPatternLayers.EMPTY;
	}

	public static BannerPatternLayers forBlock(BannerPatternLayers layers) {
		if (!Config.bannerGuard) return layers;
		layers = trim(layers);
		int count = layers.layers().size();
		if (count > blockLayersLeft) return overBudget();
		blockLayersLeft -= count;
		return layers;
	}

	// what the banner/shield item renderer gets: banners use just the layers, shields a component map
	public static Object forItem(Object argument, ItemDisplayContext context, int stackSize) {
		if (!Config.bannerGuard) return argument;
		if (argument instanceof BannerPatternLayers layers) return forItem(layers, context, stackSize);
		if (argument instanceof DataComponentMap components) {
			BannerPatternLayers layers = components.get(DataComponents.BANNER_PATTERNS);
			if (layers == null) return argument;
			BannerPatternLayers kept = forItem(layers, context, stackSize);
			if (kept == layers) return argument;
			// the shield renderer only reads these two
			return DataComponentMap.builder()
				.set(DataComponents.BASE_COLOR, components.get(DataComponents.BASE_COLOR))
				.set(DataComponents.BANNER_PATTERNS, kept)
				.build();
		}
		return argument;
	}

	private static BannerPatternLayers forItem(BannerPatternLayers layers, ItemDisplayContext context, int stackSize) {
		layers = trim(layers);
		// slots are drawn once and reused, and your own hand is only one or two items
		if (context == ItemDisplayContext.GUI || context.firstPerson()) return layers;
		int count = layers.layers().size();
		if (context == ItemDisplayContext.GROUND) count *= ItemClusterRenderState.getRenderedAmount(stackSize); // a dropped stack is a pile
		if (count > itemLayersLeft) return overBudget();
		itemLayersLeft -= count;
		return layers;
	}
}
