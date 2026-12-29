package com.crashcushion.guard;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.resources.palette.PalettedTextureManager;
import net.minecraft.resources.Identifier;

// Remembers the texture of each armor trim like vanilla does, but not without end.
public final class TrimTextures<K, V> implements Function<K, V> {
	public static final int MAX = 4096; // vanilla has a few hundred
	public static final long MAX_PIXELS = 320L << 20; // every vanilla trim in a 256x pack. Takes up to 2.5 GB
	// for a trim over the limit, which isn't drawn
	public static final PalettedTextureManager.Handle SKIPPED = new PalettedTextureManager.Handle() {
		@Override
		public Identifier textureLocation() {
			return MissingTextureAtlasSprite.getLocation();
		}

		@Override
		public float getU(float offset) {
			return offset;
		}

		@Override
		public float getV(float offset) {
			return offset;
		}
	};

	private final Map<K, V> known = new HashMap<>();
	private final Function<K, V> find;

	public TrimTextures(Function<K, V> find) {
		this.find = find;
	}

	@Override
	public V apply(K trim) {
		V texture = known.get(trim);
		if (texture != null) return texture;
		texture = find.apply(trim);
		if (texture == SKIPPED) return texture;
		if (known.size() >= MAX) known.clear(); // the same texture with other names, finding it again is quick
		known.put(trim, texture);
		return texture;
	}

	public int size() {
		return known.size();
	}
}
