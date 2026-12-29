package com.crashcushion.guard;

import java.util.Random;
import java.util.regex.Pattern;

final class SwarmOneCheck {
	static void run() {
		var vanilla = Pattern.compile("\\S*\\w@\\w\\S*\\.\\S+").asPredicate();
		var random = new Random(1);
		String letters = "a@@. \n-_\u00e9";
		int found = 0;
		for (int i = 0; i < 500_000; i++) {
			var text = new StringBuilder();
			for (int j = random.nextInt(12); j > 0; j--) text.append(letters.charAt(random.nextInt(letters.length())));
			boolean email = vanilla.test(text.toString());
			if (email) found++;
			assert EmailCheck.find(text.toString()) == email : text;
		}
		assert found > 1000 && EmailCheck.find("me@mail.com") && !EmailCheck.find("me@mail");
		long start = System.nanoTime();
		assert !EmailCheck.find("a@".repeat(16_000));
		assert System.nanoTime() - start < 50_000_000;

		assert TextGuard.head("abc", 2).equals("ab") && TextGuard.head("a\uD83D\uDE00", 2).equals("a") && TextGuard.head("a\uD83D\uDE00", 3).length() == 3;

		assert PacketGuard.chatLettersLeft() == 500_000;
		for (int i = 0; i < 10; i++) PacketGuard.takeChatLetters(50_000);
		assert PacketGuard.chatLettersLeft() < 100_000;
		PacketGuard.reset();
		assert PacketGuard.chatLettersLeft() == 500_000;
	}
}
