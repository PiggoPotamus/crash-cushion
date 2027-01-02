package com.crashcushion.guard.recover;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

// What to do with something that crashes or freezes the game, see FreezeGuard. It's only gone for you.
public final class Broken {
	private static WeakReference<Screen> lastScreen = new WeakReference<>(null);

	private static final Set<BlockEntity> HIDDEN = Collections.newSetFromMap(new WeakHashMap<>());
	private static @Nullable String name; // of the last thing that was dropped, for the log

	private Broken() {}

	static @Nullable String takeName() {
		String last = name;
		name = null;
		return last;
	}

	private static void name(Object type, BlockPos pos) {
		name = type + " at " + pos.toShortString();
	}

	public static void nameBlockEntity(ClientLevel level, BlockPos pos) {
		BlockEntity block = level.getBlockEntity(pos);
		if (block != null) name(block);
	}

	private static void name(Entity entity) {
		name(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()), entity.blockPosition());
	}

	private static void name(BlockEntity block) {
		name(BuiltInRegistries.BLOCK.getKey(block.getBlockState().getBlock()), block.getBlockPos());
	}

	/** An entity in the pictures of a frame, set when it's drawn. */
	public interface Drawn {
		void crashcushion$setEntity(int id);

		int crashcushion$entity();
	}

	/** The same for a block entity. */
	public interface DrawnBlock {
		void crashcushion$setBlock(BlockEntity block);

		@Nullable BlockEntity crashcushion$block();
	}

	public static boolean entity(Entity entity) {
		Minecraft mc = Minecraft.getInstance();
		name(entity);
		if (entity == mc.player) {
			entity.setDeltaMovement(Vec3.ZERO); // the only thing about you that a server can break and we can fix
			return false;
		}
		return remove(entity);
	}

	private static boolean remove(Entity entity) {
		Minecraft mc = Minecraft.getInstance();
		if (!(entity.level() instanceof ClientLevel level)) return false;
		if (mc.getCameraEntity() == entity && mc.player != null) mc.setCameraEntity(mc.player);
		// the server can have sent a new one with the same id by now
		if (level.getEntity(entity.getId()) == entity) level.removeEntity(entity.getId(), Entity.RemovalReason.DISCARDED);
		return entity.isRemoved();
	}

	// The world can't be changed while it's being drawn.
	public static boolean drawnEntity(int id) {
		Minecraft mc = Minecraft.getInstance();
		Entity entity = mc.level == null ? null : mc.level.getEntity(id);
		if (entity == null || entity == mc.player) return false;
		name(entity);
		mc.schedule(() -> remove(entity)); // not with its name again, that would be in the log of the next problem
		return true;
	}

	// Other mods draw some that aren't in the world, like a preview of a building. There can be a real one at the
	// same spot, so those are only not drawn anymore.
	public static boolean drawnBlockEntity(@Nullable BlockEntity block) {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null || block == null) return false;
		name(block);
		BlockPos pos = block.getBlockPos();
		if (block.getLevel() != level || level.getBlockEntity(pos) != block) return HIDDEN.add(block);
		mc.schedule(() -> {
			if (level.getBlockEntity(pos) == block) level.removeBlockEntity(pos);
		});
		return true;
	}

	public static boolean isHidden(BlockEntity block) {
		return !HIDDEN.isEmpty() && HIDDEN.contains(block);
	}

	public static boolean screen() {
		Minecraft mc = Minecraft.getInstance();
		Screen before = mc.gui.screen();
		if (before == null) return false;
		name = before.getClass().getName();
		closeScreen(mc);
		// while you're dead the same screen opens again, and would fail again
		Screen now = mc.gui.screen();
		return now == null || now.getClass() != before.getClass();
	}

	// Also tells the server that a container is closed or that you're done with the credits. It only lets you out of the End then.
	public static void closeScreen(Minecraft mc) {
		if (mc.gui.screen() instanceof WinScreen credits) credits.onClose();
		else if (mc.player != null && mc.gui.screen() instanceof AbstractContainerScreen<?>) mc.player.closeContainer();
		else if (mc.gui.screen() != null) mc.gui.setScreen(null);
	}

	// RenderReset closes it before the next frame. If that didn't work it fails again, and then this is false.
	public static boolean drawnScreen(Screen screen) {
		if (screen instanceof DeathScreen || lastScreen.get() == screen) return false;
		lastScreen = new WeakReference<>(screen);
		return true;
	}

	public static boolean particles() {
		Minecraft.getInstance().particleEngine.clearParticles();
		return true;
	}
}
