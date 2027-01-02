package com.crashcushion.alert;

import com.crashcushion.config.Config;
import java.lang.reflect.Field;
import net.minecraft.client.resources.language.I18n;
import org.jspecify.annotations.Nullable;

// What an alert is about, for verbose alerts. Either the setting that did it, or a text for limits without one.
public enum Why {
	ENTITIES_PER_SECOND("entityRefillPerSecond"),
	ENTITIES_LOADED("entityMaxLoaded"),
	ENTITIES_WAITING("entityMaxQueued"),
	ENTITY_WAITED("entityMaxWaitSeconds"),
	LOW_FPS("entityPauseBelowFps"),
	ENTITIES_DRAWN("entityDrawPoints"),
	PLAYERS_LOADED("maxPlayersLoaded"),
	PLAYERS_DRAWN("maxPlayersDrawn"),
	SHADOWS("shadowBlocksPerFrame"),
	BLOCKS_LOADED("blockEntityMaxTotal"),
	SIMPLE_BLOCKS("blockEntityMaxLightweight"),
	BLOCKS_DRAWN("blockEntityRenderBudget"),
	BLOCK_UPDATES("blockEntityUpdatesPerTick"),
	SIGNS("signTextsPerFrame"),
	BANNERS("bannerLayersPerFrame"),
	EFFECTS("particlePacketsPerSecond"),
	ONE_EFFECT("particleMaxPerPacket"),
	SERVER_PARTICLES("particleMaxPerWindow"),
	OWN_PARTICLES("particleLocalPerSecond"),
	BLOCK_EFFECTS("levelEventsPerTick"),
	STOP_SOUNDS("stopSoundMaxPerTick"),
	SAME_SOUND("soundMaxSamePerTick"),
	LONG_SOUNDS("soundMaxStreamingPerSecond"),
	MAPS("mapMaxStored"),
	MESSAGES("chatMaxPerSecond"),
	POPUPS("maxQueuedToasts"),
	DIALOG_LETTERS("dialogMaxCharacters"),
	DIALOGS_PER_SECOND("dialogMaxPerSecond"),
	DIALOGS_OFF("allowDialogs"),
	TEXT("textMaxLiteralCharacters"),
	TEXT_DISPLAY("textDisplayMaxCharacters"),
	REPEATED_TEXT("textMaxCharacters"),
	TRANSLATIONS("textMaxTranslationVisits"),
	NESTED_TRANSLATIONS("textMaxTranslationDepth"),
	ALL_TEXT_DISPLAYS("textDisplayLettersPerFrame"),
	NEW_TEXT_DISPLAYS("textDisplayLayoutPerFrame"),
	HUD_TEXT("hudTextMaxLength"),
	TAB_HEADER("tabHeaderMaxLength"),
	TAB_NAME("tabNameMaxLength"),
	SCOREBOARD("scoreboardMaxLength"),
	NAME_TAG("nameTagMaxLength"),
	TOOLTIP_LINE("tooltipLineMaxLength"),
	TOOLTIP("tooltipMaxLength"),
	TELEPORT("teleportGuard"),
	EXPLOSION("explosionGuard"),
	TURN("rotationMax"),
	CREATIVE_ITEM("creativeKickFix"),
	RECOVERED("recoverRendering"),

	TEXT_PARTS,
	TEXT_LINES,
	DEBUG_TEXT,
	ALL_NAME_TAGS,
	CHAT_LETTERS,
	ITEMS_DRAWN,
	MARKERS,
	SAME_TICK,
	BIG_EFFECTS,
	DIALOG_LAYOUT,
	ADVANCEMENTS,
	RECIPES,
	COMMANDS,
	NESTED_ITEMS,
	WOULD_KICK,
	VIEW_DISTANCE,
	CHUNK,
	MINECART,
	SCREEN_EFFECTS,
	RIDERS,
	CREDITS,
	MOUNT;

	public final @Nullable String setting;

	Why() {
		this(null);
	}

	Why(@Nullable String setting) {
		this.setting = setting;
	}

	// like "Max characters in one text (50000)"
	String text() {
		if (setting == null) return I18n.get("crashcushion.why.none", I18n.get("crashcushion.why." + name()));
		String label = I18n.get("crashcushion.option." + setting);
		try {
			Field field = Config.class.getField(setting);
			return field.getType() == boolean.class ? label : label + " (" + Config.get(field) + ")";
		} catch (NoSuchFieldException e) {
			return label;
		}
	}
}
