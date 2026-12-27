package org.domi.furnace.server.entity.motion;

import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.entity.ai.control.Mth;

/**
 * 바닐라 LivingEntity.travel 과 그 도우미(moveRelative·handleOnClimbable·getFluidFallingAdjustedMovement)의 속도 계산.
 * 몹과 플레이어 물리 그림자가 같은 코드를 쓰도록 몸 상태를 {@link MotionBody} 로 받는다. 계산 순서·float 연산은 몹 이식 그대로.
 */
public final class Travel {
    private Travel() {}

    /** LivingEntity.travel(input) 의 isControlledByLocalInstance 뒤 본문: 물 → 용암 → 땅·공중. */
    public static void travel(MotionBody b, float inX, float inY, float inZ) {
        double gravity = 0.08;
        boolean falling = b.vy() <= 0.0;
        if (falling && b.hasEffect(MobEffect.SLOW_FALLING)) gravity = 0.01;
        if (b.isInWater() && b.isAffectedByFluids() && !b.canStandOnFluidHere()) {
            double d1 = b.y();
            float f = b.isSprinting() ? 0.9F : b.getWaterSlowDown();
            float f1 = 0.02F;
            float f2 = Math.min(b.depthStrider(), 3.0F);
            if (!b.onGround()) f2 *= 0.5F;
            if (f2 > 0.0F) {
                f += (0.54600006F - f) * f2 / 3.0F;
                f1 += (b.speed() - f1) * f2 / 3.0F;
            }
            if (b.hasEffect(MobEffect.DOLPHINS_GRACE)) f = 0.96F;
            moveRelative(b, f1, inX, inY, inZ);
            b.moveSelf(b.vx(), b.vy(), b.vz());
            double mx = b.vx(), my = b.vy(), mz = b.vz();
            if (b.horizontalCollision() && b.onClimbable()) my = 0.2;
            mx *= f;
            my *= 0.8F;
            mz *= f;
            double[] adj = fluidFallingAdjustedMovement(b, gravity, falling, mx, my, mz);
            b.setDeltaMovement(adj[0], adj[1], adj[2]);
            if (b.horizontalCollision() && b.isFree(adj[0], adj[1] + 0.6F - b.y() + d1, adj[2])) b.setDeltaMovement(adj[0], 0.3F, adj[2]);
        } else if (b.isInLava() && b.isAffectedByFluids() && !b.canStandOnFluidHere()) {
            double d1 = b.y();
            moveRelative(b, 0.02F, inX, inY, inZ);
            b.moveSelf(b.vx(), b.vy(), b.vz());
            if (b.fluidHeight(false) <= b.getFluidJumpThreshold()) {
                b.setDeltaMovement(b.vx() * 0.5, b.vy() * 0.8F, b.vz() * 0.5);
                double[] adj = fluidFallingAdjustedMovement(b, gravity, falling, b.vx(), b.vy(), b.vz());
                b.setDeltaMovement(adj[0], adj[1], adj[2]);
            } else {
                b.setDeltaMovement(b.vx() * 0.5, b.vy() * 0.5, b.vz() * 0.5);
            }
            if (!b.isNoGravity()) b.setDeltaMovement(b.vx(), b.vy() - gravity / 4.0, b.vz());
            if (b.horizontalCollision() && b.isFree(b.vx(), b.vy() + 0.6F - b.y() + d1, b.vz())) b.setDeltaMovement(b.vx(), 0.3F, b.vz());
        } else {
            float blockFriction = org.domi.furnace.server.block.BlockInfo.get().friction(
                    org.domi.furnace.server.block.B.block(b.level().getBlockState(b.getBlockPosBelowThatAffectsMyMovement())));
            float friction = b.onGround() ? blockFriction * 0.91F : 0.91F;
            // handleRelativeFrictionAndCalculateMovement
            float accel = b.onGround() ? b.speed() * (0.21600002F / (blockFriction * blockFriction * blockFriction)) : 0.02F;
            moveRelative(b, accel, inX, inY, inZ);
            double[] c = handleOnClimbable(b, b.vx(), b.vy(), b.vz());
            b.setDeltaMovement(c[0], c[1], c[2]);
            b.moveSelf(b.vx(), b.vy(), b.vz());
            double mx = b.vx(), my = b.vy(), mz = b.vz();
            if ((b.horizontalCollision() || b.jumping()) && (b.onClimbable() || b.inWalkablePowderSnow())) my = 0.2;
            double y = my;
            if (b.hasEffect(MobEffect.LEVITATION)) {
                y += (0.05 * (b.getEffect(MobEffect.LEVITATION).amplifier() + 1) - my) * 0.2;
            } else if (!b.isNoGravity()) {
                y -= gravity;
            }
            if (b.shouldDiscardFriction()) b.setDeltaMovement(mx, y, mz);
            else b.setDeltaMovement(mx * friction, y * 0.98F, mz * friction);
        }
    }

    /** Entity.moveRelative(speed, input): 입력을 바라보는 방향으로 돌려 속도에 더한다(길이가 1을 넘으면 정규화). */
    public static void moveRelative(MotionBody b, float speed, float ix, float iy, float iz) {
        double x = ix, y = iy, z = iz;   // 바닐라 입력은 Vec3(double) — 길이도 double 로 잰다
        double len = x * x + y * y + z * z;
        if (len < 1.0E-7) return;
        double norm = len > 1.0 ? Math.sqrt(len) : 1.0;
        double ex = x / norm * speed, ey = y / norm * speed, ez = z / norm * speed;
        float sin = Mth.sin(b.yRot() * (float) (Math.PI / 180.0)), cos = Mth.cos(b.yRot() * (float) (Math.PI / 180.0));
        b.addDeltaMovement(ex * cos - ez * sin, ey, ez * cos + ex * sin);
    }

    /** LivingEntity.handleOnClimbable: 매달려 있으면 낙하 거리를 지우고 가로 ±0.15, 아래 −0.15 로 묶는다. */
    static double[] handleOnClimbable(MotionBody b, double dx, double dy, double dz) {
        if (b.onClimbable()) {
            b.resetFallDistance();
            // 바닐라: Mth.clamp(x, -0.15F, 0.15F) — float 리터럴이라 경계는 ±0.15000000596046448
            dx = Math.clamp(dx, -0.15000000596046448, 0.15000000596046448);
            dz = Math.clamp(dz, -0.15000000596046448, 0.15000000596046448);
            dy = Math.max(dy, -0.15000000596046448);
            if (dy < 0.0 && b.suppressSlidingDownLadder()) dy = 0.0;
        }
        return new double[] {dx, dy, dz};
    }

    /** 멈춘 몸이 travel 한 번에 얻는 y 속도(입력·충돌 없음): 땅·공중 또는 물. */
    public static double fallFromRest(MotionBody b, boolean inWater) {
        double gravity = b.hasEffect(MobEffect.SLOW_FALLING) ? 0.01 : 0.08;
        if (inWater) return fluidFallingAdjustedMovement(b, gravity, true, 0.0, 0.0, 0.0)[1];
        double y = b.hasEffect(MobEffect.LEVITATION) ? 0.05 * (b.getEffect(MobEffect.LEVITATION).amplifier() + 1) * 0.2 : b.isNoGravity() ? 0.0 : -gravity;
        return y * 0.98F;
    }

    /** LivingEntity.getFluidFallingAdjustedMovement. */
    static double[] fluidFallingAdjustedMovement(MotionBody b, double gravity, boolean falling, double mx, double my, double mz) {
        if (!b.isNoGravity() && !b.isSprinting()) {
            double d0;
            if (falling && Math.abs(my - 0.005) >= 0.003 && Math.abs(my - gravity / 16.0) < 0.003) d0 = -0.003;
            else d0 = my - gravity / 16.0;
            return new double[] {mx, d0, mz};
        }
        return new double[] {mx, my, mz};
    }
}
