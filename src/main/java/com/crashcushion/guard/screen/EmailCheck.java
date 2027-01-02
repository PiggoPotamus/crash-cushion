package com.crashcushion.guard.screen;

// Finds the same as \S*\w@\w\S*\.\S+ in one go. The pattern tries every combination, which takes minutes for "a@a@a@..."
public final class EmailCheck {
	private EmailCheck() {}

	public static boolean find(String text) {
		boolean at = false;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			boolean more = i + 1 < text.length();
			if (space(c)) at = false;
			else if (at && c == '.' && more && !space(text.charAt(i + 1))) return true;
			else if (c == '@' && i > 0 && more && word(text.charAt(i - 1)) && word(text.charAt(i + 1))) at = true;
		}
		return false;
	}

	private static boolean space(char c) {
		return c == ' ' || c >= '\t' && c <= '\r';
	}

	private static boolean word(char c) {
		return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_';
	}
}
