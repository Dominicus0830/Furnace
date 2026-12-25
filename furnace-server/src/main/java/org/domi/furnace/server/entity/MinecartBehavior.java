// 바닐라 MinecartBehavior: 광산 수레의 움직임 방식. 옛 움직임(OldMinecartBehavior)과 새 움직임(NewMinecartBehavior, minecart_improvements 실험).
// 화면 보간(lerp*·cancelLerp)은 클라이언트 몫이라 없다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.vehicle.MinecartBehavior")
abstract class MinecartBehavior {

    protected final AbstractMinecart minecart;

    protected MinecartBehavior(AbstractMinecart minecart) { this.minecart = minecart; }

    protected final ChunkLevel level() { return minecart.level; }

    /** AbstractMinecart.tick 의 가운데: 중력·레일 이동·방향·부딪힌 엔티티. */
    abstract void tick();

    abstract void moveAlongTrack();

    /** stepAlongTrack(칸, 레일 모양, 남은 거리) → 다음 걸음에 쓸 남은 거리. */
    abstract double stepAlongTrack(Pos pos, String shape, double remaining);

    /** pushAndPickupEntities: 태운 것이 있어 멈춘 이동을 이어 가야 하면 true. */
    abstract boolean pushAndPickupEntities();

    /** getMotionDirection: 기본은 보는 방향. */
    int getMotionDirection() { return Dir.fromYRot(minecart.yRot()); }

    /** getKnownMovement(velocity). */
    Vec3 getKnownMovement(Vec3 velocity) { return velocity; }

    abstract double getMaxSpeed();

    abstract double getSlowdownFactor();

    /** Player 가 나를 미는 일반 Entity.push(this) 의 수레 쪽 몫(플레이어 쪽 속도는 클라이언트 권위라 버린다). */
    protected final void pushedByPlayer(Player p) {
        if (minecart.isPassengerOfSameVehicle(p) || minecart.noPhysics) return;
        double dx = minecart.x() - p.x(), dz = minecart.z() - p.z();
        double d = Math.max(Math.abs(dx), Math.abs(dz));
        if (d >= 0.01F) {
            d = Math.sqrt(d);
            dx /= d;
            dz /= d;
            double f = 1.0 / d;
            if (f > 1.0) f = 1.0;
            dx *= f;
            dz *= f;
            dx *= 0.05F;
            dz *= 0.05F;
            if (!minecart.isVehicle() && minecart.isPushable()) minecart.push(dx, 0.0, dz);
        }
    }
}
