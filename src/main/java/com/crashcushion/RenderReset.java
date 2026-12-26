package com.crashcushion;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;
import com.mojang.renderpearl.frontend.FrontendRenderPass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.jspecify.annotations.Nullable;

// Cleans up after a frame that FreezeGuard threw away. Only in 26.3 and newer.
public final class RenderReset {
	public static @Nullable RenderPass lastPass;

	private RenderReset() {}

	// Start fresh, without whatever was on screen: chunks, particles, popups and the open screen.
	// Runs before the next frame, since the current one still has to finish.
	public static void scheduleReload(Minecraft mc) {
		mc.schedule(() -> {
			if (mc.level == null) return;
			step(mc.levelExtractor::allChanged);
			step(mc.particleEngine::clearParticles);
			step(mc.gui.toastManager()::clear);
			step(() -> {
				// also tells the server that the container is closed
				if (mc.player != null && mc.gui.screen() instanceof AbstractContainerScreen<?>) mc.player.closeContainer();
				else if (mc.gui.screen() != null) mc.gui.setScreen(null);
			});
		});
	}

	// Drawing stopped halfway, so do what the rest of the frame would have done.
	public static void afterDrawing(GameRenderer game, LevelRenderer level) {
		closePass();
		RenderSystem.isRenderingLevel = false;
		RenderSystem.getModelViewStack().clear();
		step(() -> {
			FeatureRenderDispatcher.PreparedFrame frame = game.featureRenderDispatcher().preparedFrame;
			if (frame.context != null) frame.close();
		});
		level.targets.clear();
		level.submitNodeStorage = new SubmitNodeStorage();
		game.handAndScreenSubmitNodeStorage = new SubmitNodeStorage();

		GuiRenderer gui = game.guiRenderer;
		gui.draws.clear();
		gui.firstDrawIndexAfterBlur = Integer.MAX_VALUE;
		gui.renderState.reset();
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
		} catch (RuntimeException e) {
			CrashCushion.LOGGER.warn("Couldn't reset part of the rendering", e);
		}
	}
}
