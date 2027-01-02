package com.crashcushion.guard.text;

import com.crashcushion.config.Config;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.util.RandomSource;

// Obfuscated letters come from a few random glyphs per width, picked again every second, instead
// of any glyph of any font page (which makes every letter switch textures).
public final class GlyphGuard {
	private static final int MAX_WIDTH = 64;
	private static final long REPICK_MS = 1000;

	private static final Map<GlyphSource, BakedGlyph[][]> POOLS = new IdentityHashMap<>();
	private static GlyphSource lastSource;
	private static BakedGlyph[][] lastPools;
	private static long picked;

	private GlyphGuard() {}

	public static void newFrame() {
		long now = System.currentTimeMillis();
		if (now - picked <= REPICK_MS) return;
		picked = now;
		clear();
	}

	// also when a font throws its textures away
	public static void clear() {
		POOLS.clear();
		lastSource = null;
		lastPools = null;
	}

	public static BakedGlyph pick(GlyphSource source, RandomSource random, int width, Supplier<BakedGlyph> vanilla) {
		int size = Config.obfuscatedGlyphPool;
		if (!Config.textGuard || size <= 0 || width < 0 || width >= MAX_WIDTH) return vanilla.get();
		if (source != lastSource) {
			lastSource = source;
			lastPools = POOLS.computeIfAbsent(source, key -> new BakedGlyph[MAX_WIDTH][]);
		}
		BakedGlyph[] pool = lastPools[width];
		if (pool == null || pool.length != size) pool = lastPools[width] = new BakedGlyph[size];
		int slot = random.nextInt(size);
		if (pool[slot] == null) pool[slot] = vanilla.get();
		return pool[slot];
	}
}
