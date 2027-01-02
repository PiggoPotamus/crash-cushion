package com.crashcushion.guard.text;

import com.crashcushion.alert.Alert;
import com.crashcushion.alert.Why;
import com.crashcushion.config.Config;
import com.crashcushion.guard.TokenBucket;

// How many chat messages and letters there can be, on the screen and in the log.
public final class ChatGuard {
	private static final TokenBucket CHAT = new TokenBucket();
	private static final TokenBucket CHAT_LOG = new TokenBucket();
	private static final int LOGGED_LETTERS = 1_000_000;
	private static final int LOGGED_PER_SECOND = 10_000; // 36 MB an hour, a full chat is about 5000 letters
	private static final TokenBucket CHAT_LETTERS = new TokenBucket();
	private static final int LETTERS_AT_ONCE = 500_000; // 100 full chats
	private static final int LETTERS_PER_SECOND = 100_000;

	private ChatGuard() {}

	public static synchronized void reset() {
		CHAT.reset();
		CHAT_LETTERS.reset();
	}

	// Runs on the network thread. A burst of a few hundred lines (/help, join messages) is fine,
	// thousands a second from command blocks are not.
	public static synchronized boolean blockChat() {
		if (!Config.chatGuard || CHAT.tryTake(Config.chatBurst, Config.chatMaxPerSecond)) return false;
		Alert.CHAT.hit(Why.MESSAGES);
		return true;
	}

	// Splitting a message into lines takes longer the longer it is, and 200 full ones a second are too much.
	static int chatLettersLeft() {
		if (!Config.chatGuard) return Integer.MAX_VALUE;
		CHAT_LETTERS.refill(LETTERS_AT_ONCE, LETTERS_PER_SECOND);
		return (int) CHAT_LETTERS.available();
	}

	static void takeChatLetters(int letters) {
		CHAT_LETTERS.take(letters);
	}

	// Every message is also written to the log file, whole. At the chat limit that's 36 GB an hour.
	public static boolean skipLog(int letters) {
		if (!Config.chatGuard) return false;
		CHAT_LOG.refill(LOGGED_LETTERS, LOGGED_PER_SECOND);
		if (CHAT_LOG.available() < letters) return true;
		CHAT_LOG.take(letters);
		return false;
	}
}
