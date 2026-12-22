// 사용자 엔티티 종류의 동작 — 엔티티 하나마다 객체 하나. 모든 콜백은 그 엔티티를 가진 region 스레드에서 바닐라와 같은 차례에 불린다.
package org.domi.furnace.api.entity.custom;

import org.domi.furnace.api.nbt.NbtCompound;

/**
 * 필요한 것만 재정의한다. 재정의하지 않은 걸개는 바탕 종류의 바닐라 동작 그대로다(재정의하지 않은 {@code rideTick}·{@code move} 등은 서버가 거치지도 않는다).
 * 바탕 종류와 다른 모습으로 보이게 하려면 {@link #attach} 에서 {@code entityViews().disguise(plugin, entity.entity(), Disguise.as("minecraft:…"))} 를 부른다.
 * <pre>{@code
 * customEntities().register(plugin, "guard", "minecraft:zombie", () -> new CustomEntityBehavior() {
 *     int alerts;
 *     public void attach(CustomEntity e, NbtCompound data) { alerts = data.getInt("alerts"); }   // 목표·두뇌도 여기서(저장 안 됨)
 *     public void spawn(CustomEntity e) { ... 속성 기본값·장비 ... }                            // 처음 만들 때만(저장됨)
 *     public void save(CustomEntity e, NbtCompound data) { data.putInt("alerts", alerts); }
 *     public boolean hurt(CustomEntity e, CustomEntityDamage d) { alerts++; return e.hurtDefault(d, d.amount() / 2); }
 * });
 * }</pre>
 */
public interface CustomEntityBehavior {

    /**
     * 동작이 엔티티에 붙을 때마다: 처음 만들 때(data 는 비어 있다), 저장에서 불러올 때·차원을 옮길 때(지난번 {@link #save} 가 쓴 것).
     * 바닐라가 생성자에서 다는 것(목표·두뇌·저장 안 되는 필드)을 여기서 단다. 엔티티는 이미 월드 목록에 들어 있고 스폰 이벤트 전이다.
     */
    default void attach(CustomEntity entity, NbtCompound data) {}

    /** 처음 만들 때만, {@link #attach} 다음(바닐라 finalizeSpawn 뒤 — 장비·속성 기본값처럼 저장되는 값을 고른다). */
    default void spawn(CustomEntity entity) {}

    /** 저장 직전: 다음 {@link #attach} 가 받을 데이터를 쓴다(엔티티 영속 데이터 {@code furnace:custom_data} 로 저장). */
    default void save(CustomEntity entity, NbtCompound data) {}

    /** 엔티티가 월드에서 빠질 때(죽음·지움·청크 내림·차원 이동 — 차원 이동은 새 엔티티에 다시 {@link #attach}). 붙인 보스 바·작업 정리용. */
    default void detach(CustomEntity entity) {}

    /** 바닐라 {@code Entity#tick()} 자리. 기본은 바탕 종류의 틱 그대로. */
    default void tick(CustomEntity entity) { entity.tickDefault(); }

    /** 바닐라 {@code Entity#rideTick()} 자리(무엇에 타고 있을 때 {@link #tick} 대신 불린다 — 기본 몸통이 다시 {@link #tick} 을 부른다). */
    default void rideTick(CustomEntity entity) { entity.rideTickDefault(); }

    /**
     * 바닐라 {@code Entity#move(MoverType, Vec3)} 자리(자기 이동·피스톤·셜커·탄 플레이어). 막으려면 기본을 부르지 않고, 늦추려면 값을 줄여
     * {@link CustomEntity#moveDefault} 를 부른다.
     */
    default void move(CustomEntity entity, MoverType mover, double dx, double dy, double dz) { entity.moveDefault(mover, dx, dy, dz); }

    /** 바닐라 {@code Entity#handlePortal()} 자리(포탈을 타는 처리). 부르지 않으면 포탈에 들어가도 차원을 옮기지 않는다. */
    default void handlePortal(CustomEntity entity) { entity.handlePortalDefault(); }

    /** 생물만: 바닐라 {@code LivingEntity#isAffectedByFluids()}. 거짓이면 물·용암에서 뜨거나 느려지지 않고 땅처럼 움직인다. */
    default boolean affectedByFluids(CustomEntity entity) { return entity.affectedByFluidsDefault(); }

    /** 탈것일 때: 바닐라 {@code Entity#dismountsUnderwater()}. 참이면 승객의 눈이 물에 잠길 때 내리게 한다. */
    default boolean dismountsUnderwater(CustomEntity entity) { return entity.dismountsUnderwaterDefault(); }

    /**
     * 플레이어의 오른쪽 클릭(바닐라 {@code Entity#interact} 자리 — PlayerInteractEntityEvent 가 취소되지 않았을 때, 이름표·끈·거래보다 먼저).
     * true 면 다 처리한 것(바닐라 상호작용을 건너뛰고 소비로 센다), false 면 바탕 종류의 바닐라 상호작용이 이어진다. 기본은 false.
     */
    default boolean interact(CustomEntity entity, org.domi.furnace.api.entity.Player player, org.domi.furnace.api.entity.Hand hand) { return false; }

    /** 바닐라 {@code Entity#hurt} 자리(모든 피해의 입구). 기본은 바탕 종류 그대로. 피해를 받았으면 true. */
    default boolean hurt(CustomEntity entity, CustomEntityDamage damage) { return entity.hurtDefault(damage, damage.amount()); }
}
