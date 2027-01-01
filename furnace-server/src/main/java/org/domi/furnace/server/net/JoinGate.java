// 한 틱(50ms)에 게임에 들이는 접속 수를 센다(Paper misc.max-joins-per-tick).
package org.domi.furnace.server.net;

final class JoinGate {

    private static final long TICK_NANOS = 50_000_000L;

    private long windowStart;
    private int count;

    /** limit 이 0 이하면 늘 통과. 이번 틱 몫이 남았으면 하나 쓰고 true. */
    synchronized boolean tryPass(int limit, long now) {
        if (limit <= 0) return true;
        if (count == 0 || now - windowStart >= TICK_NANOS) {
            windowStart = now;
            count = 0;
        }
        if (count >= limit) return false;
        count++;
        return true;
    }
}
