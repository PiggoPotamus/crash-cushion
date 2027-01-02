package com.crashcushion.guard;

// A text that stops a pattern once it has read too many letters. One bad pattern can go back and forth over the same
// text forever, and this is the only way to stop it. PatternCost finds the patterns that
// loop without reading any letters.
public final class CountedText implements CharSequence {
	public static final class TooMuch extends RuntimeException {
		private TooMuch() {
			super(null, null, false, false);
		}
	}

	private final String text;
	private final long max;
	private long reads;

	public CountedText(String text, long max) {
		this.text = text;
		this.max = max;
	}

	public long reads() {
		return reads;
	}

	@Override
	public char charAt(int index) {
		if (++reads > max) throw new TooMuch();
		return text.charAt(index);
	}

	@Override
	public int length() {
		return text.length();
	}

	@Override
	public CharSequence subSequence(int start, int end) {
		return text.substring(start, end);
	}

	@Override
	public String toString() {
		return text;
	}
}
