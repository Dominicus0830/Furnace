// 플러그인 NMS 엔티티 하위 클래스의 재정의 걸개(T-237, 설계 docs/compat/entity-plugin-subclass-design-2026-12-21.md) — 불안정 다리.
package org.domi.furnace.api.internal;

/**
 * 플러그인이 NMS 엔티티 클래스를 상속해 재정의한 바닐라 메서드를 서버가 바닐라와 같은 차례에 부르게 하는 걸개. 호환 계층이 그 엔티티를 월드에 넣을 때
 * ({@link ChunkInternals.EntityOp.Overrides}) 서버 엔티티에 단다. 서버는 바닐라가 그 메서드를 가상 호출하는 자리에서 {@link #has} 가 참이면 이 객체를,
 * 아니면 자기 몸통을 부른다. 재정의 안의 {@code super.x()} 는 {@link ChunkInternals.EntityEdit.DefaultCall} 로 서버 몸통을 걸개 없이 한 번 돈다.
 * 모든 입구는 그 엔티티의 주인 region 스레드에서만 불린다. 저장하지 않는다(Paper 도 하위 클래스 엔티티는 바닐라 종류로 저장된다).
 */
public abstract class EntityOverrides {

    /** 바닐라 {@code Entity#tick()} — 서버 틱 고리({@code ServerLevel#tickNonPassenger})와 {@code Entity#rideTick} 이 부른다. */
    public static final int TICK = 1;

    private final int mask;

    /** @param mask 재정의된 걸개 비트({@link #TICK} …) — 0 이면 달 이유가 없다 */
    protected EntityOverrides(int mask) {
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
