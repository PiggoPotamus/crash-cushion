package com.crashcushion.guard.screen;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.TokenBucket;
import com.crashcushion.guard.item.NestingGuard;
import com.crashcushion.guard.network.ConnectionGuard;
import com.crashcushion.guard.recover.FreezeGuard;
import com.crashcushion.guard.text.TextGuard;
import com.google.common.util.concurrent.ExecutionError;
import com.google.gson.JsonElement;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ClientboundShowDialogPacket;
import net.minecraft.server.dialog.ButtonListDialog;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.DialogListDialog;
import org.jspecify.annotations.Nullable;

// Checks a dialog before its screen is made: how big it is, its layout, and how often they open.
public final class DialogGuard {
	private static final int MAX_COLUMNS = 64;
	private static final int MAX_JSON_DEPTH = 128;
	private static final int MAX_DIALOG_DEPTH = 64; // dialogs inside dialogs
	private static final int MAX_TRANSLATIONS = 2048; // each one is measured by TextGuard too
	private static final TokenBucket OPENED = new TokenBucket();
	private static @Nullable Waiting waiting;

	// While joining there are no alerts yet, but the server can wait for an answer to its menu forever.
	private static volatile @Nullable Alert blocked;

	// The newest one over the limit. The screen before it may be waiting for exactly that one.
	private record Waiting(ClientCommonPacketListenerImpl listener, ClientboundShowDialogPacket packet, @Nullable Screen over) {}

	// Goes by where a value is, since a command can have the word "translate" in it too.
	static final class Cost {
		// A menu with a gradient has these for every letter. They change what a letter looks like, not how much work it is.
		private static final Set<String> LOOKS = Set.of("color", "shadow_color", "bold", "italic", "underlined", "strikethrough", "obfuscated");
		long left = Config.dialogMaxCharacters;
		int translations = MAX_TRANSLATIONS;

		boolean fits(JsonElement node, boolean obfuscated, int depth) {
			if (--left < 0 || depth > MAX_JSON_DEPTH) return false;
			if (node.isJsonArray()) {
				for (var item : node.getAsJsonArray()) if (!fits(item, obfuscated, depth + 1)) return false;
			} else if (node.isJsonObject()) {
				var fields = node.getAsJsonObject();
				var style = fields.get("obfuscated");
				if (style != null && style.isJsonPrimitive() && style.getAsJsonPrimitive().isBoolean()) obfuscated = style.getAsBoolean();
				for (var field : fields.entrySet()) {
					String key = field.getKey();
					if (LOOKS.contains(key) && !field.getValue().isJsonObject()) {
						left--;
						continue;
					}
					left -= key.equals("text") || key.equals("extra") ? 1 : key.length() + 3;
					// What a button does and the data of an item aren't laid out. A dialog in there is checked when it opens.
					if (key.equals("action") || key.equals("click_event") || key.equals("components")) continue;
					if (key.equals("translate") && field.getValue().isJsonPrimitive() && --translations < 0) return false;
					boolean styled = obfuscated && switch (key) {
						case "text", "fallback", "translate", "with", "extra" -> true;
						default -> false;
					};
					if (!fits(field.getValue(), styled, depth + 1)) return false;
				}
			} else if (node.isJsonPrimitive()) {
				left -= (long) node.getAsString().length() * (obfuscated ? Config.textObfuscatedWeight : 1);
			}
			return left >= 0;
		}
	}

	private DialogGuard() {}

	// Only for the ones a server opens. Clicking through a menu quickly is fine.
	public static boolean tooFast() {
		if (hasRoom()) return false;
		Alert.DIALOG_SPAM.hit(Why.DIALOGS_PER_SECOND);
		return true;
	}

	// takes the place if there is one
	private static boolean hasRoom() {
		return !Config.dialogGuard || OPENED.tryTake(Config.dialogMaxPerSecond, Config.dialogMaxPerSecond);
	}

	public static void waitForRoom(ClientCommonPacketListenerImpl listener, ClientboundShowDialogPacket packet) {
		waiting = new Waiting(listener, packet, Minecraft.getInstance().gui.screen());
	}

	public static void forgetWaiting() {
		waiting = null;
	}

	// While joining, the game doesn't tick the connection as long as a dialog is open, so this can't be done there.
	public static void tick(Minecraft mc) {
		if (blocked != null && mc.level != null) blocked = null;
		Waiting next = waiting;
		if (next == null) return;
		// something else opened or you closed it, so it would only get in the way
		boolean late = !Config.allowDialogs || !next.listener.isAcceptingMessages() || mc.gui.screen() != next.over;
		if (!late && !hasRoom()) return;
		waiting = null;
		if (!late) FreezeGuard.late(next.listener, next.packet, () -> next.listener.showDialog(next.packet.dialog(), next.over));
	}

	public static boolean block(Dialog dialog) {
		Why why = !Config.allowDialogs ? Why.DIALOGS_OFF : Config.dialogGuard ? problem(dialog) : null;
		Alert reason = why == null ? null : why == Why.DIALOGS_OFF ? Alert.DIALOGS_OFF : Alert.DIALOG;
		blocked = Minecraft.getInstance().level == null ? reason : null;
		if (reason == null) return false;
		reason.hit(why);
		return true;
	}

	public static @Nullable String whyNotJoining() {
		Alert why = blocked;
		if (why == null) return null;
		if (Minecraft.getInstance().level == null && ConnectionGuard.connected()) return why.message();
		blocked = null;
		return null;
	}

	public static void forgetBlocked() {
		blocked = null;
	}

	public static void reset() {
		blocked = null;
		OPENED.reset();
		waiting = null;
	}

	private static @Nullable Why problem(Dialog dialog) {
		// Turning it into JSON can fail without a world. The layout is checked either way.
		try {
			Why layout = layoutProblem(dialog, new IdentityHashMap<>(), 0);
			if (layout != null) return layout;
			var level = Minecraft.getInstance().level;
			DynamicOps<JsonElement> ops = level == null
				? JsonOps.INSTANCE : level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
			var tree = Dialog.DIRECT_CODEC.encodeStart(ops, dialog).resultOrPartial();
			var cost = new Cost();
			if (tree.isEmpty() || cost.fits(tree.get(), false, 0)) return null;
			return cost.left < 0 ? Why.DIALOG_LETTERS : Why.DIALOG_LAYOUT;
		} catch (RuntimeException unavailable) {
			return null;
		} catch (StackOverflowError | ExecutionError tooDeep) {
			if (!NestingGuard.outOfStack(tooDeep)) throw tooDeep;
			return Why.DIALOG_LAYOUT;
		}
	}

	private static @Nullable Why layoutProblem(Dialog dialog, IdentityHashMap<Dialog, Boolean> visited, int depth) {
		if (depth > MAX_DIALOG_DEPTH) return Why.DIALOG_LAYOUT;
		if (visited.put(dialog, true) != null) return null;
		if (dialog instanceof ButtonListDialog buttons
			&& (buttons.columns() < 1 || buttons.columns() > MAX_COLUMNS)) return Why.DIALOG_LAYOUT;
		Why title = TextGuard.whyNot(dialog.common().title());
		if (title != null) return title;
		if (dialog instanceof DialogListDialog list) {
			for (var child : list.dialogs()) {
				Why problem = child.isBound() ? layoutProblem(child.value(), visited, depth + 1) : Why.DIALOG_LAYOUT;
				if (problem != null) return problem;
			}
		}
		return null;
	}
}
