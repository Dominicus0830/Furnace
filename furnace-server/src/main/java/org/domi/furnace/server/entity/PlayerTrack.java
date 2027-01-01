// 관찰자 한 명이 다른 플레이어 하나에 대해 클라이언트에 알려 둔 것(바닐라 ServerEntity 의 마지막 전송 값). 관찰자를 가진 region 스레드 전용.
package org.domi.furnace.server.entity;

public final class PlayerTrack {
    /**
     * 플레이어가 한 틱에 서 있던 모습(바뀌지 않는 값). 대상이 그대로 있으면 틱이 지나도 같은 객체이고 관찰자들이 나눠 쓴다 —
     * 관찰자 × 대상마다 도는 길에서 객체가 같은지만 봐도 "보낼 것 없음"과 "모두와 같은 움직임"을 안다.
     */
    public static final class Pose {
        public final double x, y, z;
        public final float yaw, pitch;
        /** 바닐라 yHeadRotp: 머리 각도(256분할 내림 값). 플레이어는 머리 yaw = 몸통 yaw 로 보낸다. */
        public final int head;

        public Pose(EntityView v) {
            x = v.x();
            y = v.y();
            z = v.z();
            yaw = v.yaw();
            pitch = v.pitch();
            head = headRotp(yaw);
        }

        public boolean at(EntityView v) { return v.x() == x && v.y() == y && v.z() == z && v.yaw() == yaw && v.pitch() == pitch; }
    }

    /** 마지막으로 보낸 모습. */
    public Pose sent;
    /** 스폰할 때의 리스폰 세대와 변장 횟수 — 달라지면 지웠다 다시 스폰한다. */
    public final int generation;
    public final long epoch;

    public PlayerTrack(Pose sent, int generation, long epoch) {
        this.sent = sent;
        this.generation = generation;
        this.epoch = epoch;
    }

    /** Mth.floor(yHeadRot * 256 / 360). */
    public static int headRotp(float yaw) { return (int) Math.floor(yaw * 256.0f / 360.0f); }
}
