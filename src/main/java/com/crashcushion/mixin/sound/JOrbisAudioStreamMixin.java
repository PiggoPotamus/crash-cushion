package com.crashcushion.mixin.sound;

import com.crashcushion.config.Config;
import com.crashcushion.guard.resource.PackLimits;
import it.unimi.dsi.fastutil.floats.FloatConsumer;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.sounds.ChunkedSampleByteBuf;
import net.minecraft.client.sounds.FloatSampleSource;
import net.minecraft.client.sounds.JOrbisAudioStream;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(JOrbisAudioStream.class)
public abstract class JOrbisAudioStreamMixin implements FloatSampleSource {
	@Shadow private long samplesWritten;
	@Shadow private long totalSamplesInStream;

	@Unique private @Nullable AtomicLong crashcushion$limited;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void crashcushion$whose(InputStream file, CallbackInfo ci) {
		this.crashcushion$limited = PackLimits.limited(file) ? PackLimits.sounds() : null;
	}

	// Nothing after the end is ever played, but vanilla reads all of it in one go.
	@Inject(method = "readChunk", at = @At("HEAD"), cancellable = true)
	private void crashcushion$end(FloatConsumer output, CallbackInfoReturnable<Boolean> cir) {
		if (Config.packFixes && this.samplesWritten >= this.totalSamplesInStream) cir.setReturnValue(false);
	}

	// Silence takes almost no room in the file, but does in memory.
	@Override
	public ByteBuffer readAll() throws IOException {
		if (this.crashcushion$limited == null) return FloatSampleSource.super.readAll();
		var output = new ChunkedSampleByteBuf(16384);
		while (this.readChunk(output)) PackLimits.sound(output.size());
		PackLimits.keepSound(this.crashcushion$limited, output.size());
		return output.get();
	}
}
