package com.crashcushion.guard;

import com.crashcushion.Config;
import com.crashcushion.CrashCushion;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;

// In adventure mode the game looks every frame if your item may break the block in front of you. Comparing long lists
// of data tries every pair, so that can take minutes. Over the limit it may not.
public final class PredicateGuard {
	private static final int MAX_COMPARED = 100_000; // about 2 ms
	private static @Nullable Thread looking;
	private static int left;
	private static @Nullable CompoundTag saved;

	private PredicateGuard() {}

	// your own world keeps what vanilla says
	public static boolean begin() {
		if (!Config.vanillaCrashFixes || !CrashCushion.onClientThread()) return false;
		looking = Thread.currentThread();
		left = MAX_COMPARED;
		return true;
	}

	public static void end() {
		looking = null;
		saved = null;
	}

	public static boolean looking() {
		return looking != null && looking == Thread.currentThread();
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
