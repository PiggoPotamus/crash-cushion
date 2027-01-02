package com.crashcushion.guard;

// Regexes can go back and forth without reading a single letter, like (|){40}, which tries nothing 2^40 times.
// The game can't be stopped while it does that, so this works out beforehand how many tries fit between two
// letters. It's 1 to 3 for normal patterns.
public final class PatternCost {
	static final long TOO_MUCH = 1L << 40;

	// ways = how often it can match without using up a letter, after = how often it can end up at the same place
	// after it did use one (0 if it never does), tries = the work without reading, size = its letters
	private record Part(long ways, long after, long tries, long size) {
		static final Part NOTHING = new Part(1, 0, 0, 0);
		static final Part LETTER = new Part(0, 1, 0, 1);
		static final Part CHECK = new Part(1, 0, 1, 1); // ^ $ \b and so on

		private long paths() {
			return Math.max(1, Math.max(ways, after));
		}

		Part then(Part next) {
			long tried = add(tries, multiply(paths(), next.tries));
			if (paths() > 1) tried = add(tried, multiply(paths(), next.size));
			return new Part(multiply(ways, next.ways), Math.max(multiply(after, next.ways), next.after), tried, size + next.size);
		}

		Part or(Part other) {
			return new Part(add(ways, other.ways), Math.max(after, other.after), add(tries, other.tries), size + other.size);
		}

		Part maybeMore() {
			long again = add(ways, 1);
			return new Part(add(multiply(ways, again), 1), multiply(after, again), add(multiply(tries, again), 1), size);
		}

		Part times(long count) {
			if (count <= 1) return this;
			if (ways <= 1) return new Part(ways, after, multiply(add(tries, ways), count), size);
			long all = 1, tried = 0;
			for (long i = 0; i < count && all < TOO_MUCH; i++) {
				tried = add(tried, multiply(all, add(tries, size)));
				all = multiply(all, ways);
			}
			return new Part(all, multiply(after, all), add(tried, all), size);
		}
	}

	private final String text;
	private int at;
	private boolean unreadable;
	private int depth;

	private PatternCost(String text) {
		this.text = text;
	}

	public static long tries(String pattern) {
		PatternCost cost = new PatternCost(pattern);
		Part all = cost.choices();
		return cost.unreadable || cost.at < pattern.length() ? TOO_MUCH : all.tries;
	}

	private static long add(long a, long b) {
		return Math.min(a + b, TOO_MUCH);
	}

	private static long multiply(long a, long b) {
		return a != 0 && b > TOO_MUCH / a ? TOO_MUCH : Math.min(a * b, TOO_MUCH);
	}

	private boolean more() {
		return at < text.length() && !unreadable;
	}

	private Part choices() {
		Part all = null, current = Part.NOTHING;
		if (++depth > 200) unreadable = true;
		while (more() && text.charAt(at) != ')') {
			if (text.charAt(at) == '|') {
				at++;
				all = all == null ? current : all.or(current);
				current = Part.NOTHING;
			} else {
				current = current.then(repeated(one()));
			}
		}
		depth--;
		return all == null ? current : all.or(current);
	}

	private Part repeated(Part part) {
		while (more()) {
			char c = text.charAt(at);
			if (c == '{') {
				int end = text.indexOf('}', at);
				if (end < 0) {
					unreadable = true;
					return part;
				}
				String[] counts = text.substring(at + 1, end).split(",", 2);
				at = end + 1;
				try {
					String most = counts[counts.length - 1].trim();
					// {0} has no use, only to look like it reads a letter
					if (!most.isEmpty() && Long.parseLong(most) == 0) unreadable = true;
					part = part.times(Long.parseLong(counts[0].trim()));
				} catch (NumberFormatException e) {
					unreadable = true;
				}
				if (counts.length > 1) part = part.maybeMore();
			} else if (c == '?' || c == '*' || c == '+') {
				at++;
				part = part.maybeMore();
			} else {
				return part;
			}
			if (more() && (text.charAt(at) == '?' || text.charAt(at) == '+')) at++; // lazy or possessive
		}
		return part;
	}

	private Part one() {
		char c = text.charAt(at++);
		return switch (c) {
			case '(' -> group();
			case '[' -> {
				letters();
				yield Part.LETTER;
			}
			case '^', '$' -> Part.CHECK;
			case '\\' -> escaped();
			default -> Part.LETTER;
		};
	}

	private Part escaped() {
		if (!more()) return Part.LETTER;
		char c = text.charAt(at++);
		if (c == 'Q') {
			int end = text.indexOf("\\E", at);
			if (end == at || !more()) unreadable = true; // the same for an empty one
			at = end < 0 ? text.length() : end + 2;
			return Part.LETTER;
		}
		if (c == 'c') at++; // \c[ doesn't open anything
		if ((c == 'p' || c == 'P' || c == 'x' || c == 'N' || c == 'k' || c == 'b') && more() && (text.charAt(at) == '{' || c == 'k')) {
			int end = text.indexOf(c == 'k' ? '>' : '}', at);
			if (end < 0) unreadable = true;
			else at = end + 1;
		}
		// these don't use up a letter, or maybe not: a group that was empty can be repeated
		return "bBAzZGk123456789E".indexOf(c) >= 0 ? Part.CHECK : Part.LETTER;
	}

	private Part group() {
		boolean look = false;
		if (more() && text.charAt(at) == '?') {
			at++;
			if (!more()) return Part.LETTER;
			char kind = text.charAt(at++);
			if (kind == '=' || kind == '!') {
				look = true;
			} else if (kind == '<' && more() && (text.charAt(at) == '=' || text.charAt(at) == '!')) {
				look = true;
				at++;
			} else if (kind == '<') {
				int end = text.indexOf('>', at);
				if (end < 0) unreadable = true;
				else at = end + 1;
			} else if (kind != ':' && kind != '>') {
				for (at--; more() && text.charAt(at) != ':' && text.charAt(at) != ')'; at++) {
					if (text.charAt(at) == 'x') unreadable = true; // comments, brackets in those would confuse this
				}
				if (more() && text.charAt(at++) == ')') return Part.NOTHING;
			}
		}
		Part inside = choices();
		if (more()) at++; // the closing bracket
		if (look) return new Part(1, 0, add(inside.tries, 1), inside.size);
		return new Part(inside.ways, inside.after, add(inside.tries, inside.ways), inside.size);
	}

	// [abc], also with more of those inside
	private void letters() {
		int open = 1;
		if (more() && text.charAt(at) == '^') at++;
		if (more() && text.charAt(at) == ']') at++;
		while (more()) {
			char c = text.charAt(at++);
			if (c == '\\') {
				if (more() && text.charAt(at) == 'Q') {
					int end = text.indexOf("\\E", at);
					at = end < 0 ? text.length() : end + 2;
				} else {
					at++;
				}
			} else if (c == '[') {
				open++;
				if (more() && text.charAt(at) == '^') at++;
				if (more() && text.charAt(at) == ']') at++;
			} else if (c == ']' && --open == 0) {
				return;
			}
		}
		unreadable = true;
	}
}
