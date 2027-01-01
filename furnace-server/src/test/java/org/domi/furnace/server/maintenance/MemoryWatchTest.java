package org.domi.furnace.server.maintenance;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MemoryWatchTest {

    /** 65% 를 넘으면 켜지고, 압축으로 줄어도 50% 아래로 내려갈 때까지 이어 간다(켰다 껐다 하지 않게). */
    @Test
    void fillingStaysOnUntilRoomy() {
        assertFalse(MemoryWatch.filling(false, 0.60));
        assertTrue(MemoryWatch.filling(false, 0.65));
        assertTrue(MemoryWatch.filling(true, 0.55));
        assertFalse(MemoryWatch.filling(true, 0.49));
    }
}
