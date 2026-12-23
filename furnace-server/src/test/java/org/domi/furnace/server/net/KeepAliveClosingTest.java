package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** 닫는 중(Paper closed)의 다음 판정 시각 — 0 이 계속 나오면 쉬지 않고 다시 도는 고리가 된다. */
class KeepAliveClosingTest {

    @Test
    void closingConnectionWaitsForTheTimeout() {
        KeepAliveState k = new KeepAliveState();
        long now = 1_000_000L;
        k.time(now - 60_000L);
        k.closedTime(now - 5_000L);
        k.closed(true);
        assertEquals(10_000L, k.delayToNextCheck(now));
        assertEquals(0L, k.delayToNextCheck(now + 10_000L));
        k.closed(false);
        assertEquals(0L, k.delayToNextCheck(now));
    }
}
