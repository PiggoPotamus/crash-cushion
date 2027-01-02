package com.crashcushion.displaytext;

import com.crashcushion.config.Config;
import com.crashcushion.displaytext.mixin.FrustumAccessor;
import com.crashcushion.guard.text.TextDisplayGuard;
import com.mojang.math.Transformation;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Display.TextDisplay;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/**
 * Finds text displays that are certainly outside the view. Vanilla only does that if the display has a width and
 * height, and most don't. This moves the corners of the prepared text the same way drawing does. If all of them are
 * past the same edge of the screen, so is everything in between. Whenever it isn't sure, the display is drawn.
 */
public final class OffScreen {
	/** Left, right, bottom, top and behind you. Vanilla's view distance already covers far away. */
	private static final int PLANES = 5;
	/**
	 * Walking moves and tilts the view a bit after this is checked: at most 0.12 blocks and 1 degree.
	 * This allows 0.25 blocks and nearly 2 degrees.
	 */
	private static final float SLACK = 0.25F, SLACK_PER_BLOCK = 0.03F;

	private static final Vector4f[] planes = new Vector4f[PLANES];
	private static @Nullable Frustum planesOf;
	private static boolean steady;

	private OffScreen() {}

	public static boolean hides(TextDisplay display, Frustum frustum, double camX, double camY, double camZ, float partialTicks) {
		if (!Config.optimiseTextDisplays || !isMainView(frustum) || display.tickCount == 0) {
			return false;
		}
		if ((Object) display instanceof TextDisplayGuard.Cost cost) {
			cost.crashcushion$checkSettings(); // or it uses the size of a warning that isn't there anymore
		}
		Display.RenderState state = display.renderState();
		TextDisplay.TextRenderState text = display.textRenderState();
		TextMesh mesh = (Object) display instanceof TextCache.Holder holder && holder.displaytext$cache() != null
			? holder.displaytext$cache().mesh : null;
		if (state == null || text == null || mesh == null || mesh.bounds == null) {
			return false;
		}
		byte flags = text.flags();
		if (!((Object) display instanceof TextCache.Lines lines)
			|| !mesh.isFor(lines.displaytext$lines(), TextDisplay.getAlign(flags), (flags & TextDisplay.FLAG_SHADOW) != 0)) {
			return false;
		}
		// vanilla remembers this for the next animation, so it has to run for skipped ones too
		float progress = display.calculateInterpolationProgress(partialTicks);
		if (drawsMore(display, state, progress)) {
			return false;
		}
		float x = (float) (Mth.lerp(partialTicks, display.xOld, display.getX()) - camX);
		float y = (float) (Mth.lerp(partialTicks, display.yOld, display.getY()) - camY);
		float z = (float) (Mth.lerp(partialTicks, display.zOld, display.getZ()) - camZ);
		Matrix4fc transformation = state.transformation().get(progress).getMatrix();
		// not moved away from the entity, so the text touches this point. Most are like that, and it saves the rest
		if (transformation.m30() == 0 && transformation.m31() == 0 && transformation.m32() == 0 && isInside(x, y, z)) {
			return false;
		}
		return isOutside(mesh.bounds, pose(display, state, mesh.width(), mesh.height(), x, y, z, progress, partialTicks));
	}

	/** names, shadows and fire aren't where the text is, and minecarts can move what rides them */
	private static boolean drawsMore(TextDisplay display, Display.RenderState state, float progress) {
		return display.hasCustomName() || display.displayFireAnimation() || state.shadowRadius().get(progress) > 0
				|| display.getVehicle() instanceof AbstractMinecart;
	}

	/** A shader's shadows are drawn from the sun, with another frustum. Things behind you matter there. */
	private static boolean isMainView(Frustum frustum) {
		if (frustum == planesOf) {
			return steady;
		}
		Minecraft mc = Minecraft.getInstance();
		if (!((Object) frustum instanceof FrustumAccessor view) || frustum.getClass() != Frustum.class
			|| frustum != mc.gameRenderer.mainCamera().getCullFrustum()) {
			return false;
		}
		planesOf = frustum;
		steady = isSteady(mc);
		Matrix4fc matrix = view.displaytext$matrix();
		for (int i = 0; i < PLANES; i++) {
			Vector4f plane = matrix.frustumPlane(i, new Vector4f());
			planes[i] = plane.div(new Vector3f(plane.x, plane.y, plane.z).length());
		}
		return steady;
	}

	/** getting hurt, dying and nausea tilt or stretch the view a lot */
	private static boolean isSteady(Minecraft mc) {
		LocalPlayer player = mc.player;
		if (player == null || player.portalEffectIntensity > 0 || player.oPortalEffectIntensity > 0 || player.hasEffect(MobEffects.NAUSEA)
				|| player.getEffectBlendFactor(MobEffects.NAUSEA, 1) > 0) {
			return false;
		}
		return !(mc.gameRenderer.mainCamera().entity() instanceof LivingEntity viewer) || viewer.hurtTime <= 0 && !viewer.isDeadOrDying();
	}

	/** the same steps as DisplayRenderer.submit and submitInner */
	private static Matrix4f pose(TextDisplay display, Display.RenderState state, int width, int height, float x,
			float y, float z, float progress, float partialTicks) {
		Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
		Display.BillboardConstraints billboard = state.billboardConstraints();
		boolean turns = billboard == Display.BillboardConstraints.VERTICAL || billboard == Display.BillboardConstraints.CENTER;
		boolean tilts = billboard == Display.BillboardConstraints.HORIZONTAL || billboard == Display.BillboardConstraints.CENTER;
		float yRot = turns ? camera.yRot() - 180 : display.getYRot(partialTicks);
		float xRot = tilts ? -camera.xRot() : display.getXRot(partialTicks);

		Transformation transformation = state.transformation().get(progress);
		return new Matrix4f().translation(x, y, z)
				.rotate(new Quaternionf().rotationYXZ(-yRot * Mth.DEG_TO_RAD, xRot * Mth.DEG_TO_RAD, 0))
				.mul(transformation.getMatrix())
				.rotate(Mth.PI, 0, 1, 0)
				.scale(-0.025F, -0.025F, -0.025F)
				.translate(1 - width / 2F, -height, 0);
	}

	private static boolean isInside(float x, float y, float z) {
		for (Vector4f plane : planes) {
			// written so that NaN doesn't count as inside
			if (!(plane.x * x + plane.y * y + plane.z * z + plane.w >= 0)) {
				return false;
			}
		}
		return true;
	}

	private static boolean isOutside(TextBounds bounds, Matrix4f pose) {
		Vector3f corner = new Vector3f();
		int outside = (1 << PLANES) - 1;
		for (int i = 0; i < 8 && outside != 0; i++) {
			pose.transformPosition(bounds.corner(i, corner));
			float slack = SLACK + SLACK_PER_BLOCK * corner.length();
			for (int j = 0; j < PLANES; j++) {
				Vector4f plane = planes[j];
				// written so that NaN counts as inside
				if (!(plane.x * corner.x + plane.y * corner.y + plane.z * corner.z + plane.w < -slack)) {
					outside &= ~(1 << j);
				}
			}
		}
		return outside != 0;
	}
}
