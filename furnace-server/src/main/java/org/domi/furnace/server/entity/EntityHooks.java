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
    /** 바닐라 {@code Entity#rideTick()}. */
    public static final int RIDE_TICK = 1 << 1;
    /** 바닐라 {@code Entity#move(MoverType, Vec3)}. */
    public static final int MOVE = 1 << 2;
    /** 바닐라 {@code Entity#handlePortal()}. */
    public static final int HANDLE_PORTAL = 1 << 3;
    /** 바닐라 {@code LivingEntity#isAffectedByFluids()}. */
    public static final int AFFECTED_BY_FLUIDS = 1 << 4;
    /** 바닐라 {@code Entity#dismountsUnderwater()}. */
    public static final int DISMOUNTS_UNDERWATER = 1 << 5;
    /** 바닐라 {@code Entity#hurt(DamageSource, float)}. */
    public static final int HURT = 1 << 6;
    /** 바닐라 {@code Entity#canChangeDimensions()}. */
    public static final int CAN_CHANGE_DIMENSIONS = 1 << 7;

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

    /** 플러그인의 {@code rideTick()}. */
    public abstract void rideTick();

    /** 플러그인의 {@code move(MoverType, Vec3)} — mover 는 바닐라 MoverType 서수(SELF 0 … SHULKER 4). */
    public abstract void move(int mover, double dx, double dy, double dz);

    /** 플러그인의 {@code handlePortal()}. */
    public abstract void handlePortal();

    /** 플러그인의 {@code isAffectedByFluids()}. */
    public abstract boolean isAffectedByFluids();

    /** 플러그인의 {@code dismountsUnderwater()}. */
    public abstract boolean dismountsUnderwater();

    /** 플러그인의 {@code canChangeDimensions()}. */
    public abstract boolean canChangeDimensions();

    /** 저장 직전(saveWithoutId — 영속 데이터를 쓰기 전, 주인 스레드). 사용자 엔티티 종류가 동작 데이터를 영속 데이터에 쓴다. 기본은 아무것도 안 한다. */
    public void beforeSave(Entity e) {}

    /**
     * 플레이어가 이 엔티티를 오른쪽 클릭했다(바닐라 {@code Entity#interact} 자리 — PlayerInteractEntityEvent 를 지난 뒤, 이름표·끈·mobInteract 보다 먼저,
     * 주인 스레드). 참이면 상호작용을 다 처리했다(바닐라 상호작용은 건너뛰고 소비한 것으로 센다). 기본은 거짓(바닐라 그대로).
     */
    public boolean interact(Player p, int hand) { return false; }

    /** 엔티티가 월드에서 빠졌다(setRemoved — 죽음·지움·청크 내림·차원 이동, 주인 스레드). 기본은 아무것도 안 한다. */
    public void removed(Entity e) {}

    /**
     * 플러그인의 {@code hurt(DamageSource, float)}. 서버 피해 입구의 값 그대로: 때린 쪽(원인)·직접 엔티티·명시 위치(없으면 null).
     * 위치가 있으면 그 피해 출처(바닐라 DamageSource 의 원인·직접·위치)도 함께 준다.
     */
    public abstract boolean hurt(Entity.Damage source, float amount, Targetable attacker, Entity direct,
                                 org.domi.furnace.server.entity.damage.DamageSource positioned);
}
