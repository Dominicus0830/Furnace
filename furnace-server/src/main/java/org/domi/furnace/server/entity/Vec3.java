// 바닐라 Vec3 의 필요한 부분(탑승 부착점 계산용).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.entity.ai.control.Mth;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.phys.Vec3")
public record Vec3(double x, double y, double z) {

    public static final Vec3 ZERO = new Vec3(0.0, 0.0, 0.0);

    public Vec3 add(Vec3 o) { return new Vec3(x + o.x, y + o.y, z + o.z); }

    public Vec3 add(double dx, double dy, double dz) { return new Vec3(x + dx, y + dy, z + dz); }

    public Vec3 scale(double s) { return new Vec3(x * s, y * s, z * s); }

    /** Vec3.multiply(sx, sy, sz). */
    public Vec3 multiply(double sx, double sy, double sz) { return new Vec3(x * sx, y * sy, z * sz); }

    public Vec3 subtract(double dx, double dy, double dz) { return new Vec3(x - dx, y - dy, z - dz); }

    public Vec3 subtract(Vec3 o) { return new Vec3(x - o.x, y - o.y, z - o.z); }

    public double lengthSqr() { return x * x + y * y + z * z; }

    public double length() { return Math.sqrt(x * x + y * y + z * z); }

    public double horizontalDistanceSqr() { return x * x + z * z; }

    public Vec3 horizontal() { return new Vec3(x, 0.0, z); }

    /** projectedOn(o): o 방향 성분(o 가 0 이면 그대로 o). */
    public Vec3 projectedOn(Vec3 o) { return o.lengthSqr() == 0.0 ? o : o.scale(dot(o)).scale(1.0 / o.lengthSqr()); }

    /** normalize: 길이 1e-5F 미만이면 0. */
    public Vec3 normalize() {
        double d = Math.sqrt(x * x + y * y + z * z);
        return d < 1.0E-5F ? ZERO : new Vec3(x / d, y / d, z / d);
    }

    public double dot(Vec3 o) { return x * o.x + y * o.y + z * o.z; }

    public double distanceToSqr(double px, double py, double pz) {
        double dx = px - x, dy = py - y, dz = pz - z;
        return dx * dx + dy * dy + dz * dz;
    }

    public double distanceToSqr(Vec3 o) { return distanceToSqr(o.x, o.y, o.z); }

    public double horizontalDistance() { return Math.sqrt(x * x + z * z); }

    /** Vec3.yRot(rad): Mth 표로 y 축 회전. */
    public Vec3 yRot(float rad) {
        float c = Mth.cos(rad), s = Mth.sin(rad);
        return new Vec3(x * c + z * s, y, z * c - x * s);
    }
}
