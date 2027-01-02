// 바닐라 PositionMoveRotation(1.21.3): 위치·속도·회전 묶음. 순간이동이 정한 값과 상대 축으로 닿을 값을 셈한다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.entity.ai.control.Mth;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.PositionMoveRotation")
public record PositionMoveRotation(double x, double y, double z, double vx, double vy, double vz, float yRot, float xRot) {

    /** 지금 값(속도는 getKnownMovement — 엔티티는 제 속도). */
    public static PositionMoveRotation of(Entity e) {
        return new PositionMoveRotation(e.x(), e.y(), e.z(), e.vx(), e.vy(), e.vz(), e.yRot(), e.xRot());
    }

    /** calculateAbsolute: relatives({@link Relative} 비트)의 축은 from 에 더하고 나머지는 change 그대로. 속도는 회전 차이만큼 x 축, y 축 차례로 돌린다. */
    public static PositionMoveRotation calculateAbsolute(PositionMoveRotation from, PositionMoveRotation change, int relatives) {
        double px = (relatives & Relative.X) != 0 ? from.x : 0.0;
        double py = (relatives & Relative.Y) != 0 ? from.y : 0.0;
        double pz = (relatives & Relative.Z) != 0 ? from.z : 0.0;
        float yr = ((relatives & Relative.Y_ROT) != 0 ? from.yRot : 0.0F) + change.yRot;
        float xr = Math.clamp(((relatives & Relative.X_ROT) != 0 ? from.xRot : 0.0F) + change.xRot, -90.0F, 90.0F);   // 1.21.5~: 고개 각은 -90~90
        double dx = from.vx, dy = from.vy, dz = from.vz;
        if ((relatives & Relative.ROTATE_DELTA) != 0) {
            float ax = (float) Math.toRadians(from.xRot - xr);
            float c = Mth.cos(ax), s = Mth.sin(ax);
            double ny = dy * c + dz * s, nz = dz * c - dy * s;
            float ay = (float) Math.toRadians(from.yRot - yr);
            c = Mth.cos(ay);
            s = Mth.sin(ay);
            dy = ny;
            double nx = dx * c + nz * s;
            dz = nz * c - dx * s;
            dx = nx;
        }
        return new PositionMoveRotation(px + change.x, py + change.y, pz + change.z,
                (relatives & Relative.DELTA_X) != 0 ? dx + change.vx : change.vx,
                (relatives & Relative.DELTA_Y) != 0 ? dy + change.vy : change.vy,
                (relatives & Relative.DELTA_Z) != 0 ? dz + change.vz : change.vz, yr, xr);
    }
}
