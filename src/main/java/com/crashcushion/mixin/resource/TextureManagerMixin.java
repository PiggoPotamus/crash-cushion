package com.crashcushion.mixin.resource;

import com.crashcushion.config.Config;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Player heads can use any texture name. Each made-up one gets its own purple and black texture that stays until the
// game closes, and drawing searches all the others for each. After the first ones they share the one the game has,
// until something is registered under that name.
@Mixin(TextureManager.class)
public abstract class TextureManagerMixin {
	@Unique private static final int MAX_MISSING = 1000; // so mods that add their texture a bit late don't notice
	@Shadow @Final private Map<Identifier, ?> byPath;
	@Shadow @Final private ResourceManager resourceManager;
	@Unique private final Set<Identifier> crashcushion$missing = new HashSet<>(); // looking for a file is slow
	@Unique private int crashcushion$made;

	@ModifyVariable(method = "getTexture", at = @At("HEAD"), argsOnly = true)
	private Identifier crashcushion$share(Identifier id) {
		if (!Config.vanillaCrashFixes || this.byPath.containsKey(id)) return id;
		if (!this.crashcushion$missing.contains(id)) {
			if (this.resourceManager.getResource(id).isPresent()) return id;
			if (this.crashcushion$made < MAX_MISSING) {
				this.crashcushion$made++;
				return id;
			}
			if (this.crashcushion$missing.size() >= 50_000) this.crashcushion$missing.clear();
			this.crashcushion$missing.add(id);
		}
		return MissingTextureAtlasSprite.getLocation();
	}

	// a new pack can have them
	@Inject(method = "reload", at = @At("HEAD"))
	private void crashcushion$lookAgain(CallbackInfoReturnable<?> cir) {
		this.crashcushion$missing.clear();
	}
}
