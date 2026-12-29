package com.crashcushion.guard;

import com.crashcushion.Config;
import com.crashcushion.CrashCushion;
import com.google.gson.JsonSyntaxException;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.serialization.Codec;
import com.sun.management.OperatingSystemMXBean;
import java.io.ByteArrayInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.lang.management.ManagementFactory;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChainConfig;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.sources.DirectoryLister;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.repository.PackSource;
import org.jspecify.annotations.Nullable;

// A small zip can hold gigabytes. Limit files from other players.
// The game leaves out a file that can't be read.
public final class PackLimits {
	private static final long MB = 1 << 20;
	private static final long MAX_FILE = 64 * MB;
	private static final long MAX_MUSIC = 1024 * MB;
	private static final long MAX_SOUND = 256 * MB; // unpacked, about 25 minutes
	private static final long TOTAL_SOUNDS = memory() / 4;
	private static volatile AtomicLong sounds = new AtomicLong();
	private static final long MAX_INFO = 2 * MB; // a normal pack.mcmeta is under 1 KB
	private static final long MAX_TEXT = 16 * MB; // takes about ten times as much memory once it's read
	private static final long TOTAL_TEXT = 256 * MB;
	private static final long MAX_PIXELS = 64 * MB; // 8192x8192. Each one takes 4 bytes
	private static final long TOTAL_PIXELS = memory() / 2 / 4;
	private static final int MAX_FRAMES = 4096; // the longest one of the game has 32
	private static final int TOTAL_FRAMES = 100_000;
	private static final long MAX_EFFECT = 256 * MB; // about 120 times a normal screen
	public static final int MAX_WAITING = 100; // packs while the question about them is open

	public interface Question {
		int crashcushion$packs();
	}

	private static final int MAX_FOLDERS = 500;
	private static final long PNG = 0x89504E470D0A1A0AL;
	private static final int PNG_START = 24; // up to the size

	private PackLimits() {}

	private static long memory() {
		return ManagementFactory.getOperatingSystemMXBean() instanceof OperatingSystemMXBean system ? Math.max(system.getTotalMemorySize(), 4096 * MB) : 8192 * MB;
	}

	private static final class PackStream extends FilterInputStream {
		private final @Nullable AtomicLong bytes;
		private final @Nullable AtomicLong pixels;
		private long left;
		private boolean text;

		PackStream(InputStream stream, long max) {
			super(stream);
			PackLoad.Load load = PackLoad.owner();
			bytes = load == null ? null : load.text;
			pixels = load == null ? null : load.pixels;
			left = max;
		}

		@Override
		public int read() throws IOException {
			int read = super.read();
			if (read >= 0) count(1);
			return read;
		}

		@Override
		public int read(byte[] bytes, int offset, int length) throws IOException {
			int read = super.read(bytes, offset, length);
			if (read > 0) count(read);
			return read;
		}

		@Override
		public long skip(long amount) throws IOException {
			long skipped = super.skip(amount);
			count(skipped);
			return skipped;
		}

		@Override
		public boolean markSupported() {
			return false;
		}

		private void count(long read) throws IOException {
			left -= read;
			if (left < 0) throw new IOException("File in a resource pack is too big");
			if (text && bytes != null && bytes.addAndGet(read) > TOTAL_TEXT) throw new IOException("Too much text in a server's resource pack");
		}
	}

	public static InputStream file(boolean limit, InputStream stream) {
		return limit && Config.vanillaCrashFixes ? new PackStream(stream, MAX_FILE) : stream;
	}

	public static boolean notYours(PackLocationInfo pack) {
		// Both datapacks and resources.zip load before the local server starts. The zip even has a server/ id.
		if (pack.source() == PackSource.WORLD) return ConnectionGuard.remote();
		return PackLoad.fromServer(pack.id()) || pack.source() == PackSource.SERVER && !Minecraft.getInstance().isLocalServer();
	}

	public static int maxSide() {
		return RenderSystem.getDevice().getDeviceInfo().limits().maxTextureSize();
	}

	// Only the start of a list that's far too long.
	public static <T> Codec<List<T>> start(Codec<List<T>> list, int max) {
		return list.xmap(all -> Config.vanillaCrashFixes && all.size() > max ? List.copyOf(all.subList(0, max)) : all, all -> all);
	}

	// A picture that can't be used must not stop the whole pack from loading.
	public static boolean usable(NativeImage image, boolean cube) {
		int width = image.getWidth();
		int height = image.getHeight();
		return cube ? height == width * 6 && width <= maxSide() : Math.max(width, height) <= maxSide();
	}

	// Everything a screen effect draws in one frame. The one of spiders is 14 times the screen.
	public static void effect(PostChainConfig effect) {
		var window = Minecraft.getInstance().getWindow();
		if (Config.vanillaCrashFixes) effect(effect, window.getWidth(), window.getHeight());
	}

	public static void effect(PostChainConfig effect, int width, int height) {
		long pixels = 0;
		for (var target : effect.internalTargets().values()) pixels += pixels(target, width, height);
		for (var pass : effect.passes()) pixels += pixels(effect.internalTargets().get(pass.outputTarget()), width, height);
		if (pixels > Math.max(MAX_EFFECT, 32L * width * height)) throw new JsonSyntaxException("Screen effect draws too much: " + pixels + " pixels");
	}

	private static long pixels(PostChainConfig.@Nullable InternalTarget target, int width, int height) {
		if (target != null) {
			width = target.width().orElse(width);
			height = target.height().orElse(height);
		}
		if (Math.max(width, height) > maxSide()) throw new JsonSyntaxException("Screen effect is too big: " + width + "x" + height);
		return (long) width * height;
	}

	// Played bit by bit, so it doesn't take up memory. The game keeps all of it if it repeats.
	public static InputStream music(InputStream stream) {
		if (stream instanceof PackStream pack) pack.left = MAX_MUSIC;
		return stream;
	}

	public static boolean limited(InputStream stream) {
		return stream instanceof PackStream;
	}

	// Short sounds stay in memory until the next reload.
	public static void sound(long bytes) throws IOException {
		if (bytes > MAX_SOUND) throw new IOException("Sound in a server's resource pack is too long");
	}

	// one that's still loading after a reload counts for the pack it's from
	public static AtomicLong sounds() {
		return sounds;
	}

	public static void keepSound(AtomicLong sounds, long bytes) throws IOException {
		long before = sounds.getAndUpdate(used -> used + bytes > TOTAL_SOUNDS ? used : used + bytes); // a few load at once
		if (before + bytes <= TOTAL_SOUNDS) return;
		throw new IOException("Too many long sounds in a server's resource pack");
	}

	public static void forgetSounds() {
		sounds = new AtomicLong();
	}

	// pack.mcmeta, for every pack
	public static InputStream info(InputStream stream) {
		return Config.vanillaCrashFixes ? new PackStream(stream, MAX_INFO) : stream;
	}

	public static InputStream text(InputStream stream) {
		if (stream instanceof PackStream pack && !pack.text) {
			pack.text = true;
			pack.left = MAX_TEXT;
		}
		return stream;
	}

	// The size is at the start of a picture, so it doesn't have to be unpacked to know.
	public static InputStream picture(InputStream stream) throws IOException {
		if (!(stream instanceof PackStream pack)) return stream;
		byte[] start = stream.readNBytes(PNG_START);
		if (start.length == PNG_START) {
			ByteBuffer header = ByteBuffer.wrap(start);
			long width = header.getInt(16);
			long height = header.getInt(20);
			if (header.getLong(0) == PNG && width > 0 && height > 0) {
				long pixels = width * height;
				if (pixels > MAX_PIXELS) throw new IOException("Picture in a server's resource pack is too big: " + width + "x" + height);
				if (pack.pixels != null && pack.pixels.addAndGet(pixels) > TOTAL_PIXELS) throw new IOException("Too many big pictures in a server's resource pack");
			}
		}
		return new SequenceInputStream(new ByteArrayInputStream(start), stream);
	}

	// Pictures made from others: parts of one, or copies with other colors. A few bytes can ask for thousands.
	public static void copy(long width, long height) {
		if (!Config.vanillaCrashFixes || width <= 0 || height <= 0) return;
		PackLoad.Load load = PackLoad.owner();
		if (load == null || !load.notYours) return;
		long pixels = width * height;
		if (pixels <= MAX_PIXELS && load.pixels.addAndGet(pixels) <= TOTAL_PIXELS) return;
		if (pixels <= MAX_PIXELS) load.pixels.addAndGet(-pixels); // it's left out, so the rest can still load
		throw new IllegalArgumentException("Too many big pictures made from others in a server's resource pack");
	}

	// The list can also use the same few frames a million times.
	public static boolean tooManyFrames(PackLocationInfo pack, AnimationMetadataSection animation, int width, int height, FrameSize size) {
		if (!Config.vanillaCrashFixes || !notYours(pack)) return false;
		if (width % size.width() != 0 || height % size.height() != 0) return false; // the game leaves it out anyway
		long frames = Math.max((long) (width / size.width()) * (height / size.height()), animation.frames().map(List::size).orElse(0));
		PackLoad.Load load = PackLoad.owner();
		if (frames <= MAX_FRAMES && (load == null || load.frames.addAndGet(frames) <= TOTAL_FRAMES)) return false;
		if (frames <= MAX_FRAMES) load.frames.addAndGet(-frames);
		CrashCushion.LOGGER.warn("Leaving out an animation with {} frames of a server's resource pack", frames);
		return true;
	}

	// Each of these goes through a whole folder again.
	public static List<SpriteSource> folders(List<SpriteSource> sources) {
		if (!Config.vanillaCrashFixes || sources.size() <= MAX_FOLDERS) return sources;
		int[] folders = {0};
		List<SpriteSource> kept = sources.stream().filter(source -> !(source instanceof DirectoryLister) || ++folders[0] <= MAX_FOLDERS).toList();
		if (folders[0] > MAX_FOLDERS) CrashCushion.LOGGER.warn("A resource pack lists {} folders for one atlas, only using {}", folders[0], MAX_FOLDERS);
		return kept;
	}
}
