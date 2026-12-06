// 갑옷 거치대의 지금 상태 손잡이. 작음, 마커, 팔, 받침, 투명을 다룬다(NBT Small·Marker·ShowArms·NoBasePlate·Invisible). 같은 소유 스레드 규칙을 따른다.
package org.domi.furnace.api.entity;

public interface ArmorStandState extends LivingEntityState {

    boolean isSmall();

    void setSmall(boolean small);

    /** 마커. 판정 상자가 없어 클릭과 충돌이 안 되고, 물리가 꺼진다. */
    boolean isMarker();

    void setMarker(boolean marker);

    boolean hasArms();

    void setArms(boolean arms);

    boolean hasBasePlate();

    void setBasePlate(boolean basePlate);

    /** 거치대 자신의 투명 설정(NBT Invisible). */
    void setInvisible(boolean invisible);

    /** 자세 칸 번호(바닐라 Pose NBT 순서): 머리 0, 몸 1, 왼팔 2, 오른팔 3, 왼다리 4, 오른다리 5. */
    int POSE_HEAD = 0, POSE_BODY = 1, POSE_LEFT_ARM = 2, POSE_RIGHT_ARM = 3, POSE_LEFT_LEG = 4, POSE_RIGHT_LEG = 5;

    /** 그 자세(도, x·y·z 세 값 — 바닐라 Rotations). */
    default float[] pose(int index) { throw new UnsupportedOperationException("pose"); }

    /** 바닐라 Rotations 생성자처럼 무한·NaN 은 0, 나머지는 % 360. */
    default void setPose(int index, float x, float y, float z) { throw new UnsupportedOperationException("setPose"); }

    /** 바닐라 disabledSlots 비트(칸 번호 + 0 막힘·+8 꺼내기·+16 넣기). */
    default int disabledSlots() { throw new UnsupportedOperationException("disabledSlots"); }

    default void setDisabledSlots(int bits) { throw new UnsupportedOperationException("setDisabledSlots"); }

    /** Paper canMove: 거짓이면 움직이지 않는다(밀림·중력 포함). */
    default boolean canMove() { throw new UnsupportedOperationException("canMove"); }

    default void setCanMove(boolean canMove) { throw new UnsupportedOperationException("setCanMove"); }

    /** Paper canTick: 거짓이면 틱을 건너뛴다(장비 바뀐 것만 알린다). API 로 바꾸면 Paper.CanTickOverride 로 저장. */
    default boolean canTick() { throw new UnsupportedOperationException("canTick"); }

    default void setCanTick(boolean canTick) { throw new UnsupportedOperationException("setCanTick"); }
}
