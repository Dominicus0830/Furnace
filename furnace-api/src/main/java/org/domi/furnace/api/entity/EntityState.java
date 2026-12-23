// 엔티티 하나의 지금 상태를 그 자리에서 읽고 쓰는 손잡이. 이름, 이름표, 소리, 중력, 무적, 발광, 물리, 탑승을 다룬다.
// 그 엔티티를 가진 region 스레드에서만 쓴다. 다른 스레드에서 부르면 ThreadOwnershipException 을 던진다(MobAi 와 같은 규칙).
// 얻는 곳은 Entity.stateNow()(지금 소유 스레드일 때)와 Entity.editState(다음 틱 소유 스레드에서)다.
// 쓰기는 바닐라 setter 와 같은 경로라, 보는 플레이어 화면에는 다음 엔티티 갱신(데이터 동기화·탑승 패킷)으로 반영된다.
// 엔티티가 사라진 뒤(isValid false)의 쓰기는 아무 일도 하지 않고, 읽기는 마지막 값을 준다.
// 살아 있는 엔티티는 LivingEntityState, 갑옷 거치대는 ArmorStandState, 투사체는 ProjectileState 다.
package org.domi.furnace.api.entity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.domi.furnace.api.text.Text;

public interface EntityState extends EntityValues {

    UUID uniqueId();

    /** 종류 키(minecraft:armor_stand). */
    String type();

    /** 아직 월드에 있는가. */
    boolean isValid();

    /** 스폰 이벤트 도중(아직 월드에 오르기 전)인가. 이때 isValid 는 false 지만 죽은 것은 아니다(Paper isDead false). */
    default boolean isSpawning() { return false; }

    /** 엔티티를 지운다(바닐라 discard). 곧바로 isValid 가 false 가 된다. 이미 사라졌으면 아무 일도 하지 않는다. */
    void remove();

    /** 지금 위치(월드 키·좌표·회전). Entity.location() 은 핸들을 만든 시점 값이고, 이것은 소유 스레드에서 읽는 지금 값이다. */
    org.domi.furnace.api.world.Location location();

    /** 지금 머리 방향 yaw. 살아 있는 몹은 머리, 그 밖은 몸 방향이다. Paper getLocation 의 yaw 와 같다. */
    default float headYaw() { return location().yaw(); }

    /** 사용자 지정 이름(없으면 null). */
    Text customName();

    /** 이름을 바꾼다(바닐라 setCustomName). null 이면 지운다. */
    void setCustomName(Text name);

    boolean isCustomNameVisible();

    void setCustomNameVisible(boolean visible);

    /** 소리를 내지 않는가(NBT Silent). */
    boolean isSilent();

    void setSilent(boolean silent);

    /** 중력을 받지 않는가(NBT NoGravity). */
    boolean isNoGravity();

    void setNoGravity(boolean noGravity);

    /** 피해를 받지 않는가(NBT Invulnerable). 창작 플레이어와 /kill 은 여전히 닿는다. */
    boolean isInvulnerable();

    void setInvulnerable(boolean invulnerable);

    /** 발광 표시(NBT Glowing). 발광 효과와는 별개다. */
    boolean hasGlowingTag();

    void setGlowingTag(boolean glowing);

    /** 지금 투명 상태 비트(상태 효과·갑옷 거치대 설정이 정한 값). */
    boolean isInvisible();

    /** 지금 충돌 상자(바닐라 Entity.getBoundingBox, 월드 좌표). */
    default org.domi.furnace.api.world.Aabb boundingBox() { throw new UnsupportedOperationException("boundingBox"); }

    /** {@link Entity#noPhysics()} 의 지금 값. */
    boolean noPhysics();

    /** {@link Entity#setNoPhysics} 의 동기판(저장되지 않는다). */
    void setNoPhysics(boolean noPhysics);

    /** {@link Entity#alwaysTickActive()} 의 지금 값. */
    default boolean alwaysTickActive() { throw new UnsupportedOperationException("alwaysTickActive"); }

    /** {@link Entity#setAlwaysTickActive} 의 동기판(저장되지 않는다). */
    default void setAlwaysTickActive(boolean alwaysActive) { throw new UnsupportedOperationException("setAlwaysTickActive"); }

    /** {@link Entity#trackingRange()} 의 지금 값. */
    default int trackingRange() { throw new UnsupportedOperationException("trackingRange"); }

    /** {@link Entity#setTrackingRange} 의 동기판(저장되지 않는다). */
    default void setTrackingRange(int blocks) { throw new UnsupportedOperationException("setTrackingRange"); }

    /** {@link Entity#trackingInterval()} 의 지금 값. */
    default int trackingInterval() { throw new UnsupportedOperationException("trackingInterval"); }

    /** {@link Entity#setTrackingInterval} 의 동기판(저장되지 않는다). */
    default void setTrackingInterval(int ticks) { throw new UnsupportedOperationException("setTrackingInterval"); }

    /** 지금 자세. */
    default Pose pose() { throw new UnsupportedOperationException("pose"); }

    /** {@link Entity#setPose(Pose, boolean)} 의 동기판(Paper setPose(pose, fixed) — 자세가 바뀌면 EntityPoseChangeEvent). null 이면 서 있는 자세. */
    default void setPose(Pose pose, boolean fixed) { throw new UnsupportedOperationException("setPose"); }

    /** 지금 자세가 고정돼 있는가(Paper hasFixedPose). */
    default boolean fixedPose() { throw new UnsupportedOperationException("fixedPose"); }

    /** 남은 불 틱(바닐라 Entity.getRemainingFireTicks — 불이 꺼져 있으면 0 이하). */
    default int fireTicks() { throw new UnsupportedOperationException("fireTicks"); }

    /** 남은 불 틱을 그대로 넣는다(바닐라 setRemainingFireTicks — 불 면역·이벤트를 보지 않는다). */
    default void setFireTicks(int ticks) { throw new UnsupportedOperationException("setFireTicks"); }

    /** 명령 태그(/tag, NBT Tags)의 지금 사본. */
    default java.util.Set<String> tags() { throw new UnsupportedOperationException("tags"); }

    /** 태그를 붙인다(바닐라 addTag — 이미 있거나 1024 개면 false). */
    default boolean addTag(String tag) { throw new UnsupportedOperationException("addTag"); }

    /** 태그를 뗀다. 있었으면 true. */
    default boolean removeTag(String tag) { throw new UnsupportedOperationException("removeTag"); }

    // ------------------------------------------------------------------ 탑승

    /** 지금 탄 승객(타는 순서). 각 항목은 지금 만든 스냅샷 핸들이다. */
    List<Entity> passengers();

    /** 지금 탄 탈것. */
    Optional<Entity> vehicle();

    /**
     * passenger 를 이 엔티티에 태운다. 바닐라 startRiding(this, force=true) 와 같아서 탈것의 승객 수 제한, 웅크림, 다시 타기 대기를 보지 않는다.
     *
     * <p>다음 경우에는 false 다. 이미 탄 것을 다시 태울 때, 자기 자신이나 자기 탈것 사슬에 있는 것을 태울 때, 플러그인이 탑승 이벤트를 취소했을 때, 승객이 사라졌을 때다.
     * <p>승객은 같은 region 에 있어야 한다(아니면 ThreadOwnershipException).
     */
    boolean addPassenger(Entity passenger);

    /** passenger 가 이 엔티티에 타 있으면 내린다. 내렸으면 true. */
    boolean removePassenger(Entity passenger);

    /** 승객을 모두 내린다. 승객이 있었으면 true. */
    boolean ejectPassengers();

    /** 이 엔티티가 탈것에서 내린다. 타고 있었으면 true. */
    boolean leaveVehicle();
}
