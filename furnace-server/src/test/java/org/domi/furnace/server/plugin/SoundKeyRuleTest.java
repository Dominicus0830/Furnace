package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import java.util.regex.Pattern;
import org.domi.furnace.api.audience.Sound;
import org.junit.jupiter.api.Test;

/** 소리 이름 규칙: 글자마다 보는 판정이 바닐라 규칙의 정규식과 같다. */
class SoundKeyRuleTest {

    @Test
    void scanMatchesTheRule() {
        Pattern rule = Pattern.compile("([a-z0-9_.-]+:)?[a-z0-9_./-]+");
        Random r = new Random(3);
        String chars = "ab9_.-/::A 가";
        for (int i = 0; i < 200_000; i++) {
            StringBuilder b = new StringBuilder();
            for (int n = r.nextInt(7); n > 0; n--) b.append(chars.charAt(r.nextInt(chars.length())));
            String s = b.toString();
            assertEquals(rule.matcher(s).matches(), Sound.isValidKey(s), s);
        }
        assertTrue(Sound.isValidKey("a".repeat(32757)));
        assertFalse(Sound.isValidKey("a".repeat(32758)), "minecraft: 을 붙이면 한도를 넘는다");
        assertFalse(Sound.isValidKey(null));
    }
}
