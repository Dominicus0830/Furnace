// 서버 전역 엔티티 id 발급(1부터 증가). join이 IO 스레드서 올 수 있어 atomic.
package org.domi.furnace.server.entity;

import java.util.concurrent.atomic.AtomicInteger;

public final class EntityIdAllocator {

    private final AtomicInteger next = new AtomicInteger(0);

    /** 연달은 id count 개를 잡고 첫 id 를 돌려준다. */
    public int reserve(int count) { return next.getAndAdd(count) + 1; }

    /** 발급 상태 그 자체(값 = 마지막으로 준 번호) — NMS {@code Entity.ENTITY_COUNTER} 를 직접 올리는 플러그인과 번호가 겹치지 않게 같은 객체를 보인다. */
    public AtomicInteger counter() { return next; }

    public int next() {
        return next.incrementAndGet();
    }
}
