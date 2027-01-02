package com.crashcushion.guard.screen;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.resource.PackLimits;
import com.google.gson.JsonSyntaxException;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChainConfig;
import org.jspecify.annotations.Nullable;

// Effects over the whole screen, like the one of spiders.
public final class ScreenEffects {
	private static final long MAX_EFFECT = 256 * PackLimits.MB; // about 120 times a normal screen
	private static final int MAX_POST_EFFECTS = 16;

	private ScreenEffects() {}

	// Everything a screen effect draws in one frame. The one of spiders is 14 times the screen.
	public static void effect(PostChainConfig effect) {
		var window = Minecraft.getInstance().getWindow();
		if (Config.packFixes) effect(effect, window.getWidth(), window.getHeight());
	}

	public static void effect(PostChainConfig effect, int width, int height) {
		long pixels = 0;
		for (var target : effect.internalTargets().values()) pixels += pixels(target, width, height);
		for (var pass : effect.passes()) pixels += pixels(effect.internalTargets().get(pass.outputTarget()), width, height);
		if (pixels > Math.max(MAX_EFFECT, 32L * width * height)) {
			throw new JsonSyntaxException("Screen effect draws too much: " + pixels + " pixels");
		}
	}

	private static long pixels(PostChainConfig.@Nullable InternalTarget target, int width, int height) {
		if (target != null) {
			width = target.width().orElse(width);
			height = target.height().orElse(height);
		}
		if (Math.max(width, height) > PackLimits.maxSide()) throw new JsonSyntaxException("Screen effect is too big: " + width + "x" + height);
		return (long) width * height;
	}

	// Commands can't add the same one twice
	public static <T> List<T> limitPostEffects(List<T> effects) {
		if (!Config.vanillaCrashFixes) return effects;
		List<T> kept = effects.stream().distinct().limit(MAX_POST_EFFECTS).toList();
		if (kept.size() < effects.size()) Alert.PACKET.hit(Why.SCREEN_EFFECTS);
		return kept;
	}
}
