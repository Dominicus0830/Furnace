// 책 편집 패킷의 크기 제한(Paper item-validation.book-size). 바닐라는 쪽마다 8192자까지 받아, 받는 쪽 클라이언트가 못 여는 책을 만들 수 있다.
package org.domi.furnace.server.net;

import java.nio.charset.StandardCharsets;
import java.util.List;

final class BookLimits {
    private BookLimits() {}

    /** 한 쪽의 UTF-8 바이트 상한 — 보통 클라이언트가 쓸 수 있는 가장 긴 쪽(256자 × 4바이트). */
    static final int PAGE_BYTES_MAX = 1024;
    /** 다시 고칠 수 있을 때까지의 시간(Paper 20틱). */
    static final long EDIT_INTERVAL_NANOS = 1_000_000_000L;

    /**
     * 받지 않을 만큼 큰 책인가. 쪽이 길수록 {@code pageMax} 에 {@code totalPercent} 를 곱한 만큼까지 더 허용하고, ASCII 가 아닌 글자는
     * 그 수만큼 뺀다. {@code pageMax} 가 0 이면 제한하지 않는다(바닐라).
     */
    static boolean tooLarge(List<String> pages, int pageMax, int totalPercent) {
        if (pageMax <= 0) return false;
        double multiplier = Math.clamp(totalPercent / 100.0, 0.3, 1.0);
        long total = 0, allowed = pageMax;
        for (String page : pages) {
            int bytes = page.getBytes(StandardCharsets.UTF_8).length;
            if (bytes > PAGE_BYTES_MAX) return true;
            total += bytes;
            long wide = bytes == page.length() ? 0 : page.chars().filter(c -> c > 127).count();
            allowed = (long) (allowed + pageMax * Math.clamp(page.length() / 255.0, 0.1, 1.0) * multiplier);
            if (wide > 1) allowed -= wide;
        }
        return total > allowed;
    }
}
