package com.crashcushion.mixin.screen;

import com.crashcushion.config.Config;
import com.crashcushion.guard.text.TextGuard;
import java.util.ArrayDeque;
import net.minecraft.client.multiplayer.chat.ChatLog;
import net.minecraft.client.multiplayer.chat.LoggedChatEvent;
import net.minecraft.client.multiplayer.chat.LoggedChatMessage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Messages of players are kept for reporting them. The server can add its own text to each one, as big as it likes,
// and that isn't part of a report. When all of it together is too much, the oldest only keep what the player wrote.
@Mixin(ChatLog.class)
public abstract class ChatLogMixin {
	@Shadow @Final private LoggedChatEvent[] buffer;
	@Shadow private int nextId;
	@Unique private final ArrayDeque<int[]> crashcushion$added = new ArrayDeque<>(); // {number of the message, size}
	@Unique private int crashcushion$size;

	@Inject(method = "push", at = @At("RETURN"))
	private void crashcushion$limitAdded(LoggedChatEvent event, CallbackInfo ci) {
		while (!this.crashcushion$added.isEmpty() && this.crashcushion$added.peek()[0] < this.nextId - this.buffer.length) {
			this.crashcushion$size -= this.crashcushion$added.poll()[1];
		}
		if (!Config.textGuard || !(event instanceof LoggedChatMessage.Player player) || player.message().unsignedContent() == null) return;
		int size = TextGuard.size(player.message().unsignedContent());
		this.crashcushion$added.add(new int[] {this.nextId - 1, size});
		this.crashcushion$size += size;
		while (this.crashcushion$size > TextGuard.KEPT_SIZE) {
			int[] oldest = this.crashcushion$added.poll();
			this.crashcushion$size -= oldest[1];
			int slot = oldest[0] % this.buffer.length;
			if (this.buffer[slot] instanceof LoggedChatMessage.Player old) {
				this.buffer[slot] = LoggedChatMessage.player(old.profile(), old.message().removeUnsignedContent(), old.trustLevel());
			}
		}
	}
}
