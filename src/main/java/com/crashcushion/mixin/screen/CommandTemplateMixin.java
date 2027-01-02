package com.crashcushion.mixin.screen;

import com.crashcushion.CrashCushion;
import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.server.dialog.action.Action;
import net.minecraft.server.dialog.action.CommandTemplate;
import org.spongepowered.asm.mixin.Mixin;

// A dialog button can put what's in a text field into its command many times. Over 2 million letters the game gives
// up halfway and only logs an error, so neither the button nor Esc closes the dialog. Now it closes and sends nothing.
@Mixin(CommandTemplate.class)
public abstract class CommandTemplateMixin {
	@WrapMethod(method = "createAction")
	private Optional<ClickEvent> crashcushion$tooLong(Map<String, Action.ValueGetter> fields, Operation<Optional<ClickEvent>> original) {
		try {
			return original.call(fields);
		} catch (IllegalStateException tooLong) {
			if (!Config.vanillaCrashFixes || !CrashCushion.onClientThread()) throw tooLong;
			Alert.PACKET.hit(Why.WOULD_KICK);
			return Optional.empty();
		}
	}
}
