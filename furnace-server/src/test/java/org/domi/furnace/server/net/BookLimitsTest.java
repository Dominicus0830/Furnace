// 책 크기 제한(Paper item-validation.book-size)과 짧은 글 제한 — 보통 클라이언트가 만드는 책은 받고, 넘는 것만 거절한다.
package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class BookLimitsTest {

    private static boolean tooLarge(List<String> pages) { return BookLimits.tooLarge(pages, 2560, 98); }

    @Test
    void ordinaryBooksAreAccepted() {
        assertFalse(tooLarge(List.of()));
        assertFalse(tooLarge(Collections.nCopies(100, "a".repeat(1023))), "가장 긴 쪽 100장");
        assertFalse(tooLarge(Collections.nCopies(100, "가".repeat(255))), "한글 100장");
    }

    @Test
    void onePageOver1024BytesIsRefused() {
        assertFalse(tooLarge(List.of("a".repeat(1024))));
        assertTrue(tooLarge(List.of("a".repeat(1025))));
        assertTrue(tooLarge(List.of("가".repeat(342))), "글자 수가 아니라 바이트로 센다");
    }

    @Test
    void totalIsMeasuredAgainstTheConfiguredPageSize() {
        List<String> pages = Collections.nCopies(100, "a".repeat(1000));
        assertFalse(BookLimits.tooLarge(pages, 2560, 98));
        assertTrue(BookLimits.tooLarge(pages, 500, 98));
    }

    @Test
    void zeroTurnsTheLimitOff() { assertFalse(BookLimits.tooLarge(List.of("a".repeat(8192)), 0, 98)); }

    @Test
    void signLinesAreCutAtEightyCharacters() {
        assertEquals("a".repeat(80), ConnectionHandler.signLine("a".repeat(80)));
        assertEquals("a".repeat(80), ConnectionHandler.signLine("a".repeat(384)));
        String emoji = new String(Character.toChars(0x1F525));
        assertEquals(emoji.repeat(80), ConnectionHandler.signLine(emoji.repeat(100)), "이모지를 반으로 가르지 않는다");
    }

    @Test
    void suggestionsNeedASpaceWithinTheFirst64Characters() {
        assertFalse(ConnectionHandler.firstWordTooLong("/" + "a".repeat(63)));
        assertTrue(ConnectionHandler.firstWordTooLong("/" + "a".repeat(64)));
        assertFalse(ConnectionHandler.firstWordTooLong("/tell " + "a".repeat(300)));
        assertTrue(ConnectionHandler.firstWordTooLong("a".repeat(70) + " b"));
    }
}
