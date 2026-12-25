// 바닐라 OldMinecartBehavior(1.21.1 까지의 AbstractMinecart 움직임): 경사 가속·방향 맞춤·전동 레일 가속/제동·레일 중심선에 붙이기·높이 보정.
package org.domi.furnace.server.entity;

import java.util.List;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.types.BaseRailBlock;
import org.domi.furnace.server.entity.ai.control.Mth;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.vehicle.OldMinecartBehavior")
final class OldMinecartBehavior extends MinecartBehavior {

    OldMinecartBehavior(AbstractMinecart minecart) { super(minecart); }

    @Override
    void tick() {
        AbstractMinecart m = minecart;
        m.applyGravity();
        Pos pos = m.getCurrentBlockPosOrRailBelow();
        int state = level().getBlockState(pos);
        boolean rail = BaseRailBlock.isRail(state);
        m.setOnRails(rail);
        if (rail) {
            moveAlongTrack();
            if (B.is(state, AbstractMinecart.ACTIVATOR_RAIL)) m.activateMinecart(pos.x(), pos.y(), pos.z(), AbstractMinecart.POWERED.is(state));
        } else {
            m.comeOffTrack();
        }
        m.applyEffectsFromBlocks();
        m.setXRot(0.0F);
        double d = m.xo - m.x(), e = m.zo - m.z();
        if (d * d + e * e > 0.001) {
            m.setYRot((float) (Mth.atan2(e, d) * 180.0 / Math.PI));
            if (m.isFlipped()) m.setYRot(m.yRot() + 180.0F);
        }
        double f = Mth.wrapDegrees(m.yRot() - m.yRotO);
        if (f < -170.0 || f >= 170.0) {
            m.setYRot(m.yRot() + 180.0F);
            m.setFlipped(!m.isFlipped());
        }
        m.setXRot(m.xRot() % 360.0F);
        m.setYRot(m.yRot() % 360.0F);
        pushAndPickupEntities();
    }

    @Override
    void moveAlongTrack() {
        Pos pos = minecart.getCurrentBlockPosOrRailBelow();
        int state = level().getBlockState(pos);
        minecart.resetFallDistance();
        double d = minecart.x(), e = minecart.y(), f = minecart.z();
        Vec3 before = getPos(d, e, f);
        e = pos.y();
        boolean powered = false, braking = false;
        if (B.is(state, AbstractMinecart.POWERED_RAIL)) {
            powered = AbstractMinecart.POWERED.is(state);
            braking = !powered;
        }
        double g = 0.0078125;
        if (minecart.isInWater()) g *= 0.2;
        double mx = minecart.vx(), my = minecart.vy(), mz = minecart.vz();
        String shape = AbstractMinecart.SHAPE.valueName(state);
        switch (shape) {
            case "ascending_east" -> { minecart.setDeltaMovement(mx - g, my, mz); e++; }
            case "ascending_west" -> { minecart.setDeltaMovement(mx + g, my, mz); e++; }
            case "ascending_north" -> { minecart.setDeltaMovement(mx, my, mz + g); e++; }
            case "ascending_south" -> { minecart.setDeltaMovement(mx, my, mz - g); e++; }
            default -> {}
        }
        mx = minecart.vx();
        my = minecart.vy();
        mz = minecart.vz();
        int[][] ex = AbstractMinecart.exits(shape);
        int[] a = ex[0], b = ex[1];
        double h = b[0] - a[0], i = b[2] - a[2];
        double j = Math.sqrt(h * h + i * i);
        double k = mx * h + mz * i;
        if (k < 0.0) {
            h = -h;
            i = -i;
        }
        double l = Math.min(2.0, Math.sqrt(mx * mx + mz * mz));
        minecart.setDeltaMovement(l * h / j, my, l * i / j);
        if (minecart.firstPassenger() instanceof Player p) {
            // 탄 플레이어가 누른 방향으로 멈춘 수레를 조금씩 민다
            Vec3 intent = p.getLastClientMoveIntent();
            double n = minecart.vx() * minecart.vx() + minecart.vz() * minecart.vz();
            if (intent != Vec3.ZERO && n < 0.01) {
                minecart.setDeltaMovement(minecart.vx() + intent.x() * 0.001, minecart.vy(), minecart.vz() + intent.z() * 0.001);
                braking = false;
            }
        }
        if (braking) {
            double o = Math.sqrt(minecart.vx() * minecart.vx() + minecart.vz() * minecart.vz());
            if (o < 0.03) minecart.setDeltaMovement(0.0, 0.0, 0.0);
            else minecart.setDeltaMovement(minecart.vx() * 0.5, minecart.vy() * 0.0, minecart.vz() * 0.5);
        }
        double p = pos.x() + 0.5 + a[0] * 0.5, q = pos.z() + 0.5 + a[2] * 0.5;
        double r = pos.x() + 0.5 + b[0] * 0.5, s = pos.z() + 0.5 + b[2] * 0.5;
        h = r - p;
        i = s - q;
        double t;
        if (h == 0.0) {
            t = f - pos.z();
        } else if (i == 0.0) {
            t = d - pos.x();
        } else {
            double u = d - p, v = f - q;
            t = (u * h + v * i) * 2.0;
        }
        d = p + h * t;
        f = q + i * t;
        minecart.setPos(d, e, f);
        double w = minecart.isVehicle() ? 0.75 : 1.0;
        double max = minecart.getMaxSpeed();
        minecart.move(Entity.MOVER_SELF, Math.clamp(w * minecart.vx(), -max, max), 0.0, Math.clamp(w * minecart.vz(), -max, max));
        if (a[1] != 0 && Entity.floor(minecart.x()) - pos.x() == a[0] && Entity.floor(minecart.z()) - pos.z() == a[2]) {
            minecart.setPos(minecart.x(), minecart.y() + a[1], minecart.z());
        } else if (b[1] != 0 && Entity.floor(minecart.x()) - pos.x() == b[0] && Entity.floor(minecart.z()) - pos.z() == b[2]) {
            minecart.setPos(minecart.x(), minecart.y() + b[1], minecart.z());
        }
        Vec3 slowed = minecart.applyNaturalSlowdown(new Vec3(minecart.vx(), minecart.vy(), minecart.vz()));
        minecart.setDeltaMovement(slowed.x(), slowed.y(), slowed.z());
        Vec3 after = getPos(minecart.x(), minecart.y(), minecart.z());
        if (after != null && before != null) {
            double y = (before.y() - after.y()) * 0.05;
            double z = Math.sqrt(minecart.vx() * minecart.vx() + minecart.vz() * minecart.vz());
            if (z > 0.0) minecart.setDeltaMovement(minecart.vx() * ((z + y) / z), minecart.vy(), minecart.vz() * ((z + y) / z));
            minecart.setPos(minecart.x(), after.y(), minecart.z());
        }
        int aa = Entity.floor(minecart.x()), ab = Entity.floor(minecart.z());
        if (aa != pos.x() || ab != pos.z()) {
            double ac = Math.sqrt(minecart.vx() * minecart.vx() + minecart.vz() * minecart.vz());
            minecart.setDeltaMovement(ac * (aa - pos.x()), minecart.vy(), ac * (ab - pos.z()));
        }
        if (powered) {
            double ad = Math.sqrt(minecart.vx() * minecart.vx() + minecart.vz() * minecart.vz());
            if (ad > 0.01) {
                minecart.setDeltaMovement(minecart.vx() + minecart.vx() / ad * 0.06, minecart.vy(), minecart.vz() + minecart.vz() / ad * 0.06);
            } else {
                double ae = minecart.vx(), af = minecart.vz();
                if ("east_west".equals(shape)) {
                    if (minecart.isRedstoneConductor(pos.west())) ae = 0.02;
                    else if (minecart.isRedstoneConductor(pos.east())) ae = -0.02;
                } else {
                    if (!"north_south".equals(shape)) return;
                    if (minecart.isRedstoneConductor(pos.north())) af = 0.02;
                    else if (minecart.isRedstoneConductor(pos.south())) af = -0.02;
                }
                minecart.setDeltaMovement(ae, minecart.vy(), af);
            }
        }
    }

    /** getPos(x, y, z): 그 칸이 레일이면 레일 선 위의 점(경사는 높이까지), 아니면 null. */
    public Vec3 getPos(double x, double y, double z) {
        int i = Entity.floor(x), j = Entity.floor(y), k = Entity.floor(z);
        if (B.isTag(level().getBlockState(new Pos(i, j - 1, k)), "minecraft:rails")) j--;
        int state = level().getBlockState(new Pos(i, j, k));
        if (!BaseRailBlock.isRail(state)) return null;
        int[][] ex = AbstractMinecart.exits(AbstractMinecart.SHAPE.valueName(state));
        int[] a = ex[0], b = ex[1];
        double d = i + 0.5 + a[0] * 0.5, e = j + 0.0625 + a[1] * 0.5, f = k + 0.5 + a[2] * 0.5;
        double g = i + 0.5 + b[0] * 0.5, h = j + 0.0625 + b[1] * 0.5, l = k + 0.5 + b[2] * 0.5;
        double m = g - d, n = (h - e) * 2.0, o = l - f;
        double t;
        if (m == 0.0) {
            t = z - k;
        } else if (o == 0.0) {
            t = x - i;
        } else {
            double p = x - d, q = z - f;
            t = (p * m + q * o) * 2.0;
        }
        x = d + m * t;
        y = e + n * t;
        z = f + o * t;
        if (n < 0.0) y++;
        else if (n > 0.0) y += 0.5;
        return new Vec3(x, y, z);
    }

    /** 레일 위 한 걸음은 새 움직임만 쓴다. */
    @Override
    double stepAlongTrack(Pos pos, String shape, double remaining) { return 0.0; }

    @Override
    boolean pushAndPickupEntities() {
        AABB box = minecart.boundingBox().inflate(0.2F, 0.0, 0.2F);
        if (minecart.isRideable() && minecart.vx() * minecart.vx() + minecart.vz() * minecart.vz() >= 0.01) {
            List<Entity> list = level().getEntities(minecart, box, en -> !en.isSpectator() && en.isPushable() && !en.collisionExempt(minecart));
            for (Entity en : list) {
                if (!(en instanceof IronGolem) && !(en instanceof AbstractMinecart) && !minecart.isVehicle() && !en.isPassenger()) {
                    if (minecart.collides(en)) en.startRiding(minecart);
                } else if (minecart.isPassengerOfSameVehicle(en) || minecart.collides(en)) {
                    en.push(minecart);
                }
            }
            // 플레이어는 태우지 않고 Player.push(this)(일반 Entity.push): 수레만 밀린다. 바닐라 목록 안 순서와 달리 엔티티 뒤에 둔다.
            List<Player> players = new java.util.ArrayList<>();
            level().forEachPlayerIn(box, players::add);
            for (Player p : players) if (p.isAlive() && p.gameMode() != org.domi.furnace.server.world.GameMode.SPECTATOR
                    && (minecart.isPassengerOfSameVehicle(p) || minecart.collides(p))) pushedByPlayer(p);
        } else {
            for (Entity en : level().getEntities(minecart, box, en -> !en.isSpectator())) {
                if (!minecart.hasPassenger(en) && en.isPushable() && en instanceof AbstractMinecart && minecart.collides(en)) en.push(minecart);
            }
        }
        return false;
    }

    /** Player 가 나를 미는 일반 Entity.push(this) 의 수레 쪽 몫(플레이어 쪽 속도는 클라이언트 권위라 버린다). */
    private void pushedByPlayer(Player p) {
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

    /** getMotionDirection: 뒤집혔으면 반대 방향의 시계 방향, 아니면 보는 방향의 시계 방향. */
    @Override
    int getMotionDirection() {
        int d = super.getMotionDirection();
        return minecart.isFlipped() ? Dir.clockWise(Dir.opposite(d)) : Dir.clockWise(d);
    }

    @Override
    Vec3 getKnownMovement(Vec3 v) { return new Vec3(Math.clamp(v.x(), -0.4, 0.4), v.y(), Math.clamp(v.z(), -0.4, 0.4)); }

    /** getMaxSpeed: 0.4(물속 0.2) — 플러그인이 정한 최고 속도도 물속에서는 절반. */
    @Override
    double getMaxSpeed() { return minecart.isInWater() ? minecart.maxSpeed / 2.0 : minecart.maxSpeed; }

    @Override
    double getSlowdownFactor() { return minecart.frictionState == 1 ? 1.0 : minecart.isVehicle() || !minecart.slowWhenEmpty ? 0.997 : 0.96; }
}
