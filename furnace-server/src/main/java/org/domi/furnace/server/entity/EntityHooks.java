// 플러그인 NMS 엔티티 하위 클래스의 재정의 걸개 — 서버 쪽 모양(T-237, 설계 docs/compat/entity-plugin-subclass-design-2026-12-21.md).
package org.domi.furnace.server.entity;

/**
 * 플러그인이 재정의한 바닐라 메서드를 서버가 바닐라와 같은 차례에 부르게 하는 걸개. 서버 엔티티는 이 서버 쪽 형식만 알고, 호환 다리
 * ({@code ChunkInternalsImpl})가 {@code api.internal.EntityOverrides} 를 이 형식으로 감싸 단다 — 엔티티 핵심이 api.internal 을 가리키지 않게
 * (docs/ops/adapter-boundary.md ③). 비트 값은 {@code EntityOverrides} 와 같다(다리 시험이 지킨다).
 * 모든 입구는 그 엔티티의 주인 region 스레드에서만 불린다. 저장하지 않는다.
 */
public abstract class EntityHooks {

    /** 바닐라 {@code Entity#tick()}. */
    public static final int TICK = 1;

    private final int mask;

    protected EntityHooks(int mask) {
        if (mask == 0) throw new IllegalArgumentException("no overridden hook");
        this.mask = mask;
    }

    /** 그 걸개 메서드를 플러그인 클래스가 재정의했나. */
    public final boolean has(int hook) { return (mask & hook) != 0; }

    /** 재정의된 걸개 비트. */
    public final int mask() { return mask; }

    /** 플러그인의 {@code tick()}. */
    public abstract void tick();
}
