package com.crashcushion.guard;

// What's being drawn right now. Shaders draw the world once more for the shadows, before or after the main view.
// Those get as much as the main view, but don't take anything from it and don't decide what's shown in the next frame.
public final class DrawPass {
	private static boolean drawing;
	private static boolean world; // and not a menu, your hand or a totem
	private static boolean main = true;

	private DrawPass() {}

	// also after a frame that crashed halfway
	public static void newFrame() {
		world = false;
		main = true;
		BlockEntityGuard.newFrame();
		EntityGuard.newFrame();
		GlyphGuard.newFrame();
		TextDisplayGuard.newFrame();
		TextGuard.newFrame();
		ItemGuard.newFrame();
		BannerGuard.newPass();
		ShadowGuard.newPass();
	}

	public static void startMainView() {
		main = true;
		BlockEntityGuard.newPass();
		BannerGuard.newPass();
		EntityGuard.newPass();
		TextDisplayGuard.newPass();
		TextGuard.newPass();
		ItemGuard.newPass();
		ShadowGuard.newPass();
	}

	public static boolean drawing() {
		return drawing;
	}

	public static void setDrawing(boolean on) {
		drawing = on;
	}

	public static void setMain(boolean on) {
		main = on;
	}

	public static void setWorld(boolean on) {
		world = on;
	}

	public static boolean main() {
		return main;
	}

	public static boolean world() {
		return world;
	}

	public static boolean shadows() {
		return world && !main;
	}
}
