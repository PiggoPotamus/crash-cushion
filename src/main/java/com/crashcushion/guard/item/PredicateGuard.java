package com.crashcushion.guard.item;

import com.crashcushion.CrashCushion;
import com.crashcushion.config.Config;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;

// In adventure mode the game looks every frame if your item may break the block in front of you. Comparing long lists
// of data tries every pair, so that can take minutes. Over the limit, the item may not break the block.
public final class PredicateGuard {
	private static final int MAX_COMPARED = 100_000;
	private static @Nullable Thread looking;
	private static int left;
	private static @Nullable CompoundTag saved;

	private PredicateGuard() {}

	// your own world keeps what vanilla says
	public static boolean begin() {
		if (!Config.itemFixes || !CrashCushion.onClientThread()) return false;
		looking = Thread.currentThread();
		left = MAX_COMPARED;
		return true;
	}

	public static void end() {
		looking = null;
		saved = null;
	}

	public static boolean looking() {
		return looking == Thread.currentThread();
	}

	public static boolean tooMany() {
		return looking() && --left < 0;
	}

	// it's the same block for the whole look
	public static CompoundTag saved(BlockEntity block, RegistryAccess registries) {
		if (saved == null) saved = block.saveWithFullMetadata(registries);
		return saved;
	}
}
