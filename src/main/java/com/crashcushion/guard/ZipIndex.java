package com.crashcushion.guard;

import com.crashcushion.CrashCushion;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

// To find the files in a folder, vanilla goes through the whole zip, once for every folder, namespace and overlay.
// With a lot of each that takes hours. Sorted by name, a folder is all in one place.
public final class ZipIndex {
	private static final int MAX_FILES = 500_000;
	private static final int MAX_OVERLAYS = 256;
	private static final int MAX_NAMESPACES = 2000;
	private static final Map<ZipFile, ZipIndex> INDEXES = Collections.synchronizedMap(new WeakHashMap<>());

	private final List<ZipEntry> files = new ArrayList<>();

	private ZipIndex(ZipFile zip) {
		var all = zip.entries();
		while (all.hasMoreElements() && files.size() < MAX_FILES) files.add(all.nextElement());
		if (all.hasMoreElements()) CrashCushion.LOGGER.warn("Resource pack {} has over {} files, ignoring the rest", zip.getName(), MAX_FILES);
		files.sort(Comparator.comparing(ZipEntry::getName)); // two with the same name stay in order
	}

	public static Enumeration<ZipEntry> startingWith(ZipFile zip, String start) {
		return INDEXES.computeIfAbsent(zip, ZipIndex::new).find(start);
	}

	// It takes about 100 bytes a file, and the packs stay open. If something looks again it's made again.
	static void forget() {
		INDEXES.clear();
	}

	private Enumeration<ZipEntry> find(String start) {
		int low = 0;
		int high = files.size();
		while (low < high) {
			int middle = (low + high) >>> 1;
			if (files.get(middle).getName().compareTo(start) < 0) low = middle + 1;
			else high = middle;
		}
		int first = low;
		return new Enumeration<>() {
			private int next = first;

			@Override
			public boolean hasMoreElements() {
				return next < files.size() && files.get(next).getName().startsWith(start);
			}

			@Override
			public ZipEntry nextElement() {
				if (!hasMoreElements()) throw new NoSuchElementException();
				return files.get(next++);
			}
		};
	}

	public static List<String> overlays(List<String> overlays) {
		if (overlays.size() <= MAX_OVERLAYS) return overlays;
		CrashCushion.LOGGER.warn("A resource pack has {} overlays, only using {}", overlays.size(), MAX_OVERLAYS);
		return overlays.subList(0, MAX_OVERLAYS);
	}

	public static Set<String> namespaces(Set<String> namespaces) {
		if (namespaces.size() <= MAX_NAMESPACES) return namespaces;
		CrashCushion.LOGGER.warn("A resource pack has {} namespaces, only using {}", namespaces.size(), MAX_NAMESPACES);
		return namespaces.stream().sorted(Comparator.comparing((String name) -> !name.equals("minecraft"))).limit(MAX_NAMESPACES).collect(Collectors.toSet());
	}
}
