package com.crashcushion.guard.item;

import com.crashcushion.config.Config;
import com.crashcushion.guard.recover.FreezeGuard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.jspecify.annotations.Nullable;

// Every recipe packet rebuilds the whole recipe book and its search index, and unlocking recipes
// through advancements sends one packet per recipe. The recipes are still added straight away, but
// the rebuild happens at most once every few ticks.
public final class RecipeGuard {
	private static final int TICKS_BETWEEN = 10;
	private static @Nullable ClientPacketListener owner;
	private static @Nullable Runnable rebuild;
	private static int wait;

	private RecipeGuard() {}

	// true = it'll run later
	public static boolean defer(ClientPacketListener listener, Runnable refresh) {
		if (!Config.toastGuard) {
			reset();
			return false;
		}
		owner = listener;
		rebuild = refresh;
		return true;
	}

	public static void reset() {
		owner = null;
		rebuild = null;
		wait = 0;
	}

	public static void tick(Minecraft mc) {
		if (wait > 0) wait--;
		if (rebuild == null || wait > 0) return;
		Runnable run = rebuild;
		ClientPacketListener listener = owner;
		boolean current = mc.level != null && mc.player != null && mc.getConnection() == owner;
		rebuild = null;
		owner = null;
		if (current) {
			wait = TICKS_BETWEEN;
			FreezeGuard.late(listener, null, run);
		}
	}
}
