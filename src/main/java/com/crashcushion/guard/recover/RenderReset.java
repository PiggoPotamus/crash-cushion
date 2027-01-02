package com.crashcushion.guard.recover;

import com.crashcushion.CrashCushion;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;
import com.mojang.renderpearl.frontend.FrontendRenderPass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.jspecify.annotations.Nullable;

// Cleans up after a frame that FreezeGuard threw away. Only in 26.3 and newer.
public final class RenderReset {
	public static @Nullable RenderPass lastPass;

	private RenderReset() {}

	// what's checked before every frame: toasts and reading the screen out loud
	public static boolean popups() {
		Minecraft.getInstance().gui.toastManager().clear();
		return Broken.screen();
	}

	// Start fresh, without whatever was on screen: chunks, particles, popups and the open screen.
	// Runs before the next frame, since the current one still has to finish.
	public static void scheduleReload(Minecraft mc) {
		Screen broken = mc.gui.screen();
		var level = mc.level;
		var player = mc.player;
		mc.schedule(() -> {
			if (level == null || mc.level != level || mc.player != player) return;
			step(mc.levelExtractor::allChanged);
			step(mc.particleEngine::clearParticles);
			step(mc.gui.toastManager()::clear);
			if (mc.gui.screen() == broken) step(() -> Broken.closeScreen(mc)); // packets come first and can open another one
		});
	}

	// Drawing stopped halfway, so do what the rest of the frame would have done.
	public static void afterDrawing(GameRenderer game, LevelRenderer level) {
		closePass();
		RenderSystem.isRenderingLevel = false;
		game.useUiLightmap = false;
		RenderSystem.getModelViewStack().clear();
		RenderSystem.disableScissorForRenderTypeDraws();
		step(() -> {
			FeatureRenderDispatcher.PreparedFrame frame = game.featureRenderDispatcher().preparedFrame;
			if (frame.context != null) frame.close();
		});
		level.targets.clear();
		// it still has the world in it, and in the menu nothing else clears it
		LevelRenderState state = game.gameRenderState().levelRenderState;
		step(state::reset);
		state.playerCompiledSectionCallback = null;
		level.submitNodeStorage = new SubmitNodeStorage();
		game.handAndScreenSubmitNodeStorage = new SubmitNodeStorage();

		GuiRenderer gui = game.guiRenderer;
		gui.draws.clear();
		gui.firstDrawIndexAfterBlur = Integer.MAX_VALUE;
		gui.renderState.reset();
		step(gui::invalidateItemAtlas); // an item could be half drawn in there, and it would stay like that
		step(() -> dropVertices(gui.vertexBuffer));
		step(() -> dropVertices(game.renderBuffers().stagedVertexBuffer()));
		step(gui.vertexBuffer::endFrame);
		step(gui::endFrame);
		step(game.renderBuffers()::endFrame);
		step(game.fogRenderer::endFrame);
		step(game.resourcePool::endFrame);
	}

	// Nothing else can be drawn or even shown while a pass is open.
	private static void closePass() {
		if (!(RenderSystem.getDevice().createCommandEncoder() instanceof FrontendCommandEncoder encoder)) return;
		if (!encoder.isInRenderPass() || !(lastPass instanceof FrontendRenderPass pass)) return;
		step(pass::close);
		// close refuses to finish if a debug label was left open
		if (encoder.isInRenderPass()) step(pass.onFinish);
	}

	// Without this a half written vertex would crash the next frame too.
	private static void dropVertices(StagedVertexBuffer vertices) {
		vertices.lastVertexBuilder = null;
		vertices.lastBuildingDraw = null;
		for (StagedVertexBuffer.Draw draw : vertices.draws) draw.freeVertexData();
		vertices.draws.clear();
		ByteBufferBuilder.Result unfinished = vertices.stagingBuffer.build();
		if (unfinished != null) unfinished.close();
		vertices.stagingBuffer.discard();
	}

	// one part failing shouldn't stop the others
	private static void step(Runnable reset) {
		try {
			reset.run();
		} catch (RuntimeException | StackOverflowError | LinkageError e) {
			CrashCushion.LOGGER.warn("Couldn't reset part of the rendering", e);
		}
	}
}
