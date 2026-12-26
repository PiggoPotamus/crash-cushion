package com.crashcushion;

import com.crashcushion.guard.BlockEntityGuard;
import com.crashcushion.guard.ConnectionGuard;
import com.crashcushion.guard.DialogGuard;
import com.crashcushion.guard.EntityGuard;
import com.crashcushion.guard.PacketGuard;
import com.crashcushion.guard.ParticleGuard;
import com.crashcushion.guard.RecipeGuard;
import com.crashcushion.guard.SoundGuard;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CrashCushion implements ClientModInitializer {
	public static final String MOD_ID = "crashcushion";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	// Shared Minecraft classes also run on the integrated server.
	public static boolean onClientThread() {
		Minecraft client = Minecraft.getInstance();
		return client != null && client.isSameThread();
	}

	@Override
	public void onInitializeClient() {
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			ConnectionGuard.onDisconnected(client.isLocalServer());
			ConnectionGuard.reset();
			DialogGuard.reset();
			ParticleGuard.reset();
			RecipeGuard.reset();
			PacketGuard.reset();
			SoundGuard.onReload();
		});
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> BadBundles.addWarning(stack, lines));
		ClientTickEvents.END_CLIENT_TICK.register(CrashCushion::tick);
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "status"), new StatusHud());
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registries) -> registerCommands(dispatcher));
		ConnectionGuard.startWatchdog();
	}

	private static void tick(Minecraft mc) {
		SoundGuard.tick();
		PacketGuard.tick();
		BlockEntityGuard.tick(mc);
		EntityGuard.tick(mc);
		ParticleGuard.tick();
		RecipeGuard.tick(mc);
	}

	private static void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
		dispatcher.register(ClientCommands.literal("toggledialogs").executes(context -> {
			Component state = Config.toggleDialogs()
				? Component.translatable("crashcushion.allowed").withStyle(ChatFormatting.GREEN)
				: Component.translatable("crashcushion.blocked").withStyle(ChatFormatting.RED);
			context.getSource().sendFeedback(Component.literal("[Crash Cushion] ").withStyle(ChatFormatting.GOLD)
				.append(Component.translatable("crashcushion.state", state).withStyle(ChatFormatting.GRAY)));
			return 1;
		}));
		dispatcher.register(ClientCommands.literal(MOD_ID).executes(context -> {
			// wait a tick, or closing the chat screen would close this one too
			Minecraft mc = Minecraft.getInstance();
			mc.schedule(() -> mc.gui.setScreen(new ConfigScreen(mc.gui.screen())));
			return 1;
		}));
	}
}
