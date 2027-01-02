// 탈것에 탈 수 있는 것(바닐라에서 승객은 Entity, 플레이어도 Entity 다).
// 설계: Furnace 의 플레이어는 Entity 가 아니라서 승객 목록은 이 봉인 인터페이스(Entity 또는 Player)로 담는다.
// 탈것(vehicle)도 둘 다 된다 — 바닐라 /ride 는 플레이어에 태우지 않지만 startRiding(player) 자체는 막지 않아 플러그인이 플레이어 위에 태운다.
// 배·말처럼 종류를 보는 자리는 vehicleEntity() 를 쓴다(플레이어 탈것이면 null).
// 승객 목록·탈것 연결은 두 쪽을 모두 가진 region 스레드만 바꾼다. 다른 region 의 것을 태우면 곧바로 뿌리 탈것의 region 으로 옮긴다(Region.gatherRiders).
// 플레이어의 vehicle·passengers 는 IO 스레드·다른 region 이 읽으므로 volatile.
package org.domi.furnace.server.entity;

public sealed interface Rider permits Entity, Player {

    int id();

    double eyeY();

    double x();

    double y();

    double z();

    /** 지금 탄 탈것(없으면 null). */
    Rider vehicle();

    /** 지금 탄 탈것이 플레이어가 아닌 엔티티면 그것, 아니면 null — 탈것의 종류를 보는 자리용. */
    default Entity vehicleEntity() { return vehicle() instanceof Entity e ? e : null; }

    /** getPassengers: 바꿀 수 없는 목록(바뀔 때마다 새 목록). */
    java.util.List<Rider> passengers();

    default boolean isVehicle() { return !passengers().isEmpty(); }

    default Rider firstPassenger() { var l = passengers(); return l.isEmpty() ? null : l.get(0); }

    default boolean hasPassenger(Rider r) { return passengers().contains(r); }

    /** getRootVehicle: 타고 있지 않으면 자기 자신. */
    default Rider rootVehicle() {
        Rider e = this;
        for (Rider v = e.vehicle(); v != null; v = e.vehicle()) e = v;
        return e;
    }

    /** isPassengerOfSameVehicle: 뿌리 탈것이 같다. */
    default boolean isPassengerOfSameVehicle(Rider r) { return rootVehicle() == r.rootVehicle(); }

    /** hasIndirectPassenger: 승객의 승객까지. */
    default boolean hasIndirectPassenger(Rider r) {
        for (Rider v = r.vehicle(); v != null; v = v.vehicle()) if (v == this) return true;
        return false;
    }

    /** getIndirectPassengers(승객의 승객까지, 앞에서부터). */
    default void collectIndirectPassengers(java.util.List<Rider> out) {
        for (Rider r : passengers()) {
            out.add(r);
            r.collectIndirectPassengers(out);
        }
    }

    /** countPlayerPassengers() > 0: 승객의 승객까지 플레이어가 있다(TickRateManager.isEntityFrozen). */
    default boolean carriesPlayer() {
        for (Rider r : passengers()) if (r instanceof Player || r.carriesPlayer()) return true;
        return false;
    }

    /** hasExactlyOnePlayerPassenger: 승객의 승객까지 센 플레이어가 꼭 하나. */
    default boolean hasExactlyOnePlayerPassenger() {
        if (!isVehicle()) return false;
        java.util.List<Rider> all = new java.util.ArrayList<>();
        collectIndirectPassengers(all);
        int n = 0;
        for (Rider r : all) if (r instanceof Player) n++;
        return n == 1;
    }

    boolean isPlayer();

    /** getKnownMovement: 지난 틱의 움직임(플레이어는 클라이언트가 알린 것). */
    Vec3 getKnownMovement();

    /** supportQuadLeashAsHolder: 네 줄 끈으로 잡는다(행복한 가스트·가스트). */
    default boolean supportQuadLeashAsHolder() { return false; }

    /** notifyLeashHolder: 끈에 매인 것이 당김 처리 전에 알린다. */
    default void notifyLeashHolder(Leashable leashed) {}

    /** notifyLeasheeRemoved: 잡고 있던 끈 하나가 없어졌다. */
    default void notifyLeasheeRemoved(Leashable leashed) {}

    default boolean isPassenger() { return vehicle() != null; }

    /** 바닐라 승객 쪽 getVehicleAttachmentPoint(vehicle): 승객 발에서 탈것에 닿는 점까지. */
    Vec3 vehicleAttachmentPoint(Rider vehicle);

    /** positionRider 의 MoveFunction(Entity::setPos). */
    void setRidingPos(double x, double y, double z);

    /** positionRider(passenger): 내 승객이면 승객 자리(getPassengerRidingPosition − 승객의 탈것 부착점)로 옮긴다. */
    void positionRider(Rider r);

    /** getDismountLocationForPassenger: 이 탈것에서 내릴 자리. */
    Vec3 getDismountLocationForPassenger(Rider r);

    /** getControllingPassenger: 조종하는 승객(플레이어 탈것은 늘 없음). */
    Rider getControllingPassenger();

    /** 탈것이 바꾸는 연결(바닐라 Entity.vehicle 필드 쓰기). Entity 의 startRiding/removeVehicle 만 부른다. */
    void setVehicleField(Rider vehicle);

    /** 승객 목록 쓰기. Entity 의 addPassenger/removePassenger 만 부른다. */
    void setPassengersField(java.util.List<Rider> passengers);

    /** 지금 있는 레벨(아직 region 에 들지 않은 플레이어는 null). */
    org.domi.furnace.server.block.ChunkLevel levelNow();

    /** 월드에서 빠졌다(바닐라 Entity.isRemoved). */
    boolean isRemoved();

    org.domi.furnace.server.block.Pos blockPosition();

    java.util.UUID uuid();

    /** 내릴 때(removePassenger) 다시 타기까지 기다림(boardingCooldown = 60). */
    void setBoardingCooldown(int ticks);

    /** 내리는 일을 플러그인이 취소할 수 없는 경우(탈것이 사라짐·순간이동·차원 이동·접속 종료)에 stopRiding 동안 켜 둔다. */
    boolean dismountForced();

    void setDismountForced(boolean forced);

    /** 지금 내리는 까닭(플러그인 이벤트용). {@link Entity#dismount} 가 stopRiding 동안만 둔다. 모르면 null. */
    org.domi.furnace.api.event.entity.DismountReason dismountReason();

    void setDismountReason(org.domi.furnace.api.event.entity.DismountReason reason);

    /** stopRiding: 탈것에서 내린다(살아 있는 것은 내릴 자리로 옮긴다). */
    void stopRiding();

    /** startRiding(vehicle, force): 탈것 주인 region 스레드에서만 부른다. */
    boolean startRiding(Rider v, boolean force);

    /** canRide(vehicle): 승객 쪽 조건(웅크리지 않음·다시 타기 기다림 끝). */
    boolean canRide(Rider vehicle);

    /** isShiftKeyDown. */
    boolean isShiftKeyDown();

    /** 바닐라 canControlVehicle: non_controlling_rider 종류가 아니다. */
    default boolean canControlVehicle() { return true; }

    /** 몸 높이(탈것 내릴 자리 계산용). */
    float bbHeight();

    float bbWidth();

    float riderYRot();

    /** 바닐라 Entity.getXRot: 위·아래 각. */
    float riderXRot();

    /** 충돌 상자(선택자의 dx·dy·dz 겹침 판정용). */
    AABB boundingBox();

    /** 지금 있는 차원 키(minecraft:overworld …). */
    String dimensionKey();

    /** 종류 이름(minecraft:player, minecraft:cow …). */
    String typeName();

    /** 바닐라 Entity.getDisplayName. */
    org.domi.furnace.api.text.Text displayName();

    /** 선택자 name= 이 비교하는 이름(커스텀 이름이 없으면 null). 플레이어는 접속 이름. */
    String selectorName();

    /** 바닐라 Entity.getTags — 읽기 전용 사본(순서는 HashSet 순서). */
    java.util.Set<String> getTags();

    /** 바닐라 Entity.addTag: 1024 개를 넘으면 거짓. 새로 넣었으면 참. */
    boolean addTag(String tag);

    /** 바닐라 Entity.removeTag. */
    boolean removeTag(String tag);
}
