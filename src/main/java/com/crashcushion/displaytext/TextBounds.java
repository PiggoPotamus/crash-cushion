package com.crashcushion.displaytext;

import org.joml.Vector3f;

/** The box around everything a text display draws, in text coordinates. */
final class TextBounds {
	private float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
	private float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;

	void add(float x, float y, float z) {
		minX = Math.min(minX, x);
		minY = Math.min(minY, y);
		minZ = Math.min(minZ, z);
		maxX = Math.max(maxX, x);
		maxY = Math.max(maxY, y);
		maxZ = Math.max(maxZ, z);
	}

	/** one of the 8 corners */
	Vector3f corner(int index, Vector3f target) {
		return target.set((index & 1) == 0 ? minX : maxX, (index & 2) == 0 ? minY : maxY, (index & 4) == 0 ? minZ : maxZ);
	}
}
