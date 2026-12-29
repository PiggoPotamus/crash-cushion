package com.crashcushion.displaytext;

import net.minecraft.world.entity.Display;
import org.jspecify.annotations.Nullable;

/** Lives in the text display entity, so it disappears together with it. */
public final class TextCache {
	/** font version the lines were split with */
	public int splitVersion;
	@Nullable TextMesh mesh;

	/** Added to the entity and to its render state. */
	public interface Holder {
		/** null in a render state that didn't get one from its entity */
		@Nullable TextCache displaytext$cache();

		void displaytext$cache(TextCache cache);
	}

	/** Added to the entity. */
	public interface Lines {
		/** the lines it would draw now, null if it has to split them first */
		Display.TextDisplay.@Nullable CachedInfo displaytext$lines();
	}
}
