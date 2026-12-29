package com.crashcushion.displaytext;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** A big picture takes a few MB, so the ones behind you or far away don't stay prepared forever. */
public final class KeptMeshes {
	private static final long KEEP_MS = 10_000, CHECK_MS = 1000;

	private static final Set<TextMesh> MESHES = Collections.newSetFromMap(new IdentityHashMap<>());
	private static long checked;

	private KeptMeshes() {}

	static void add(TextMesh mesh) {
		MESHES.add(mesh);
	}

	static void release(TextMesh mesh) {
		MESHES.remove(mesh);
		mesh.forgetQuads();
	}

	/** how many are prepared, for the tests */
	public static int count() {
		return MESHES.size();
	}

	public static void newFrame() {
		long now = System.currentTimeMillis();
		if (now - checked < CHECK_MS) {
			return;
		}
		checked = now;
		MESHES.removeIf(mesh -> {
			if (now - mesh.lastDrawn < KEEP_MS) {
				return false;
			}
			mesh.forgetQuads();
			return true;
		});
	}
}
