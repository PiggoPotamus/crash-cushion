package com.crashcushion.guard;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

// What to do with something that crashes or freezes the game, see FreezeGuard. It's only gone for you.
public final class Broken {
	private Broken() {}

	/** An entity in the pictures of a frame, set when it's drawn. */
	public interface Drawn {
		void crashcushion$setEntity(int id);

		int crashcushion$entity();
	}

	public static boolean entity(Entity entity) {
		Minecraft mc = Minecraft.getInstance();
		if (entity == mc.player) {
			entity.setDeltaMovement(Vec3.ZERO); // the only thing about you that a server can break and we can fix
			return false;
		}
		if (!(entity.level() instanceof ClientLevel level)) return false;
		if (mc.getCameraEntity() == entity && mc.player != null) mc.setCameraEntity(mc.player);
		level.removeEntity(entity.getId(), Entity.RemovalReason.DISCARDED);
		return entity.isRemoved();
	}

	// The world can't be changed while it's being drawn.
	public static boolean drawnEntity(int id) {
		Minecraft mc = Minecraft.getInstance();
		Entity entity = mc.level == null ? null : mc.level.getEntity(id);
		if (entity == null || entity == mc.player) return false;
		mc.schedule(() -> entity(entity));
		return true;
	}

	public static boolean drawnBlockEntity(BlockPos pos) {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null || level.getBlockEntity(pos) == null) return false;
		mc.schedule(() -> level.removeBlockEntity(pos));
		return true;
	}

	public static boolean screen() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() == null) return false;
		mc.gui.setScreen(null);
		return true;
	}

	public static boolean particles() {
		Minecraft.getInstance().particleEngine.clearParticles();
		return true;
	}
}
