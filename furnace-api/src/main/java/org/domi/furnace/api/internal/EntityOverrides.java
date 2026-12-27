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
    /** 바닐라 {@code Entity#rideTick()} — 서버 틱 고리의 승객 틱({@code ServerLevel#tickPassenger}). */
    public static final int RIDE_TICK = 1 << 1;
    /** 바닐라 {@code Entity#move(MoverType, Vec3)} — 자기 이동·피스톤·셜커 상자·셜커·탄 플레이어의 이동. */
    public static final int MOVE = 1 << 2;
    /** 바닐라 {@code Entity#handlePortal()} — baseTick·떨어지는 블록·수레 틱의 포털 처리. */
    public static final int HANDLE_PORTAL = 1 << 3;
    /** 바닐라 {@code LivingEntity#isAffectedByFluids()} — 이동의 유체 처리·유체 속 점프. */
    public static final int AFFECTED_BY_FLUIDS = 1 << 4;
    /** 바닐라 {@code Entity#dismountsUnderwater()} — 눈이 물에 잠긴 승객이 이 탈것에서 내리는가. */
    public static final int DISMOUNTS_UNDERWATER = 1 << 5;
    /** 바닐라 {@code Entity#hurt(DamageSource, float)} — 모든 피해의 입구. 인자는 {@link Hurt} 하나. */
    public static final int HURT = 1 << 6;
    /** 바닐라 {@code Entity#canChangeDimensions()} — 차원문(네더·엔드·게이트웨이)에 들 수 있는가. */
    public static final int CAN_CHANGE_DIMENSIONS = 1 << 7;

    /**
     * 피해 한 번(바닐라 {@code DamageSource} + 양). 걸개 쪽에서 서버가 만들고, {@code DefaultCall(HURT, [Hurt])} 로 되돌아온다.
     * @param type 피해 종류 이름("minecraft:…")
     * @param causing 원인 엔티티(getEntity — 화살이면 쏜 쪽), 없으면 null
     * @param direct 직접 엔티티(getDirectEntity), 없으면 null
     * @param position 명시 위치(x y z), 없으면 null
     * @param origin 서버가 만든 피해면 그 서버 값(불투명 — 같은 출처로 {@code super.hurt} 하면 서버가 원래 값 그대로 쓴다), 아니면 null
     */
    public record Hurt(String type, float amount, org.domi.furnace.api.entity.Entity causing, org.domi.furnace.api.entity.Entity direct,
                       double[] position, Object origin) {
        public Hurt {
            java.util.Objects.requireNonNull(type, "type");
            if (position != null && position.length != 3) throw new IllegalArgumentException("position is x y z");
        }
    }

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

    /** 플러그인의 {@code rideTick()}. */
    public abstract void rideTick();

    /** 플러그인의 {@code move(MoverType, Vec3)}. mover 는 바닐라 {@code MoverType} 서수(SELF 0, PLAYER 1, PISTON 2, SHULKER_BOX 3, SHULKER 4). */
    public abstract void move(int mover, double dx, double dy, double dz);

    /** 플러그인의 {@code handlePortal()}. */
    public abstract void handlePortal();

    /** 플러그인의 {@code isAffectedByFluids()}. */
    public abstract boolean isAffectedByFluids();

    /** 플러그인의 {@code dismountsUnderwater()}. */
    public abstract boolean dismountsUnderwater();

    /** 플러그인의 {@code canChangeDimensions()}. */
    public abstract boolean canChangeDimensions();

    /** 플러그인의 {@code hurt(DamageSource, float)}. */
    public abstract boolean hurt(Hurt hurt);
}
