package com.crashcushion.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.crashcushion.Alert;
import com.crashcushion.Config;
import com.crashcushion.guard.BlockEntityGuard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.blockentity.BlockEntityWithBoundingBoxRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityWithBoundingBoxRenderState;
import net.minecraft.core.Vec3i;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BoundingBoxRenderable;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Structure, jigsaw and test instance blocks with "show air" draw a marker on every air block in
// their box, every frame. A 48x48x48 box is 110k markers each, so a few of them lock up the game.
@Mixin(BlockEntityWithBoundingBoxRenderer.class)
public abstract class BoundingBoxRendererMixin {
	@Inject(method = "extract", at = @At("HEAD"), cancellable = true)
	private static <T extends BlockEntity & BoundingBoxRenderable> void crashcushion$skipHugeScan(T blockEntity, BlockEntityWithBoundingBoxRenderState state, CallbackInfo ci) {
		if (!Config.blockEntityGuard) return;
		BoundingBoxRenderable.RenderableBox box = blockEntity.getRenderableBox();
		BoundingBoxRenderable.Mode mode = blockEntity.renderMode();
		Vec3i size = box.size();
		long volume = (long) Math.max(0, size.getX()) * Math.max(0, size.getY()) * Math.max(0, size.getZ());
		if (volume <= Config.structureMaxShowAirVolume) return;
		LocalPlayer player = Minecraft.getInstance().player;
		state.isVisible = player != null && (player.canUseGameMasterBlocks() || player.isSpectator());
		state.box = box;
		state.mode = mode == BoundingBoxRenderable.Mode.BOX_AND_INVISIBLE_BLOCKS ? BoundingBoxRenderable.Mode.BOX : mode;
		state.invisibleBlocks = null;
		state.structureVoids = null;
		Alert.STRUCTURE.hit();
		ci.cancel();
	}

	@WrapOperation(method = "renderInvisibleBlocks", at = @At(value = "INVOKE", target = "Lnet/minecraft/gizmos/Gizmos;cuboid(Lnet/minecraft/world/phys/AABB;Lnet/minecraft/gizmos/GizmoStyle;)Lnet/minecraft/gizmos/GizmoProperties;"))
	private GizmoProperties crashcushion$frameBudget(AABB aabb, GizmoStyle style, Operation<GizmoProperties> original) {
		return BlockEntityGuard.drawAirMarker() ? original.call(aabb, style) : null;
	}
}
