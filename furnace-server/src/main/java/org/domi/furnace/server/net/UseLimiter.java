// 우클릭 요청(use_item·use_item_on) 제한 — Paper(CraftBukkit) ServerGamePacketListenerImpl.checkLimit 과 같은 셈. 바닐라에는 없다.
package org.domi.furnace.server.net;

/** 연결마다 하나. 네트워크 스레드만 쓴다. */
final class UseLimiter {

    /** 한 창 안에서 첫 요청 뒤로 받아 주는 수(Paper 8). */
    static final int EXTRA_PER_WINDOW = 8;

    // 쓰는 곳은 네트워크 스레드지만 플러그인의 checkLimit 이 다른 스레드에서 부를 수 있다
    private volatile long windowStart = -1;
    private volatile int extra;

    /**
     * {@code now}(벽시계 밀리초)에 받은 요청을 처리해도 되는가. 창은 그 안의 첫 요청에서 열리고, 창 안에서는 첫 요청과 그 뒤 여덟 개까지 받는다.
     * 거짓이면 Paper 처럼 조용히 버린다. {@code windowMs} 가 0 이면 제한하지 않는다(바닐라).
     */
    boolean allow(long now, int windowMs) {
        if (windowMs <= 0) return true;
        if (windowStart != -1 && now - windowStart < windowMs) return extra++ < EXTRA_PER_WINDOW;
        windowStart = now;
        extra = 0;
        return true;
    }
}
