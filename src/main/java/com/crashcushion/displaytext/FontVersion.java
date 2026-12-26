package com.crashcushion.displaytext;

/** Goes up whenever glyphs are thrown away (resource reload, font options), so anything made from older ones can be spotted. */
public final class FontVersion {
	public static int current;

	private FontVersion() {}
}
