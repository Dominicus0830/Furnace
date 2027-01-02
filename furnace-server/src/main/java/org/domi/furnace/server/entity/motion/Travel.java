package org.domi.furnace.server.entity.motion;

import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.entity.ai.control.Mth;

/**
 * 바닐라 LivingEntity.travel 과 그 도우미(moveRelative·handleOnClimbable·getFluidFallingAdjustedMovement)의 속도 계산.
 * 몹과 플레이어 물리 그림자가 같은 코드를 쓰도록 몸 상태를 {@link MotionBody} 로 받는다. 계산 순서·float 연산은 몹 이식 그대로.
 */
public final class Travel {
    private Travel() {}

    /** LivingEntity.travel(input) 의 isControlledByLocalInstance 뒤 본문: 유체 → 활강 → 땅·공중. */
    public static void travel(MotionBody b, float inX, float inY, float inZ) {
        if ((b.isInWater() || b.isInLava()) && b.isAffectedByFluids() && !b.canStandOnFluidHere()) travelInFluid(b, inX, inY, inZ);
        else if (b.isFallFlying()) travelFallFlying(b, inX, inY, inZ);
        else travelInAir(b, inX, inY, inZ);
    }

    /** LivingEntity.getEffectiveGravity: 지금 내려가는 중이고 느린 낙하면 0.01 까지만. 중력을 끄면 0. */
    static double effectiveGravity(MotionBody b) {
        double g = b.isNoGravity() ? 0.0 : b.attributeValue(Attribute.GRAVITY);
        return b.vy() <= 0.0 && b.hasEffect(MobEffect.SLOW_FALLING) ? Math.min(g, 0.01) : g;
    }

    private static void travelInAir(MotionBody b, float inX, float inY, float inZ) {
        boolean ground = b.onGround();
        float friction = ground ? org.domi.furnace.server.block.BlockInfo.get().friction(
                org.domi.furnace.server.block.B.block(b.level().getBlockState(b.getBlockPosBelowThatAffectsMyMovement()))) : 1.0F;
        float drag = friction * 0.91F;
        // handleRelativeFrictionAndCalculateMovement. 사람이 모는 몸의 공중 가속(speed × 0.1)은 서버에서 travel 을 돌지 않아 없다
        moveRelative(b, ground ? b.speed() * (0.21600002F / (friction * friction * friction)) : 0.02F, inX, inY, inZ);
        double[] c = handleOnClimbable(b, b.vx(), b.vy(), b.vz());
        b.setDeltaMovement(c[0], c[1], c[2]);
        b.moveSelf(b.vx(), b.vy(), b.vz());
        double mx = b.vx(), my = b.vy(), mz = b.vz();
        if ((b.horizontalCollision() || b.jumping()) && (b.onClimbable() || b.inWalkablePowderSnow())) my = 0.2;
        double y = my;
        var levitation = b.getEffect(MobEffect.LEVITATION);
        if (levitation != null) y += (0.05 * (levitation.amplifier() + 1) - my) * 0.2;
        else y -= effectiveGravity(b);   // 이동이 끝난 속도로 내려가는 중인지 본다
        if (b.shouldDiscardFriction()) b.setDeltaMovement(mx, y, mz);
        else b.setDeltaMovement(mx * drag, y * (b.isFlyingAnimal() ? drag : 0.98F), mz * drag);
    }

    private static void travelInFluid(MotionBody b, float inX, float inY, float inZ) {
        boolean falling = b.vy() <= 0.0;
        double y0 = b.y();
        double gravity = effectiveGravity(b);
        if (b.isInWater()) {
            float f = b.isSprinting() ? 0.9F : b.getWaterSlowDown();
            float f1 = 0.02F;
            float f2 = (float) b.attributeValue(Attribute.WATER_MOVEMENT_EFFICIENCY);
            if (!b.onGround()) f2 *= 0.5F;
            if (f2 > 0.0F) {
                f += (0.54600006F - f) * f2;
                f1 += (b.speed() - f1) * f2;
            }
            if (b.hasEffect(MobEffect.DOLPHINS_GRACE)) f = 0.96F;
            moveRelative(b, f1, inX, inY, inZ);
            b.moveSelf(b.vx(), b.vy(), b.vz());
            double my = b.vy();
            if (b.horizontalCollision() && b.onClimbable()) my = 0.2;
            my *= 0.8F;
            b.setDeltaMovement(b.vx() * f, fluidFallingAdjustedY(b, gravity, falling, my), b.vz() * f);
        } else {
            moveRelative(b, 0.02F, inX, inY, inZ);
            b.moveSelf(b.vx(), b.vy(), b.vz());
            if (b.fluidHeight(false) <= b.getFluidJumpThreshold()) {
                b.setDeltaMovement(b.vx() * 0.5, fluidFallingAdjustedY(b, gravity, falling, b.vy() * 0.8F), b.vz() * 0.5);
            } else {
                b.setDeltaMovement(b.vx() * 0.5, b.vy() * 0.5, b.vz() * 0.5);
            }
            if (gravity != 0.0) b.setDeltaMovement(b.vx(), b.vy() - gravity / 4.0, b.vz());
        }
        if (b.horizontalCollision() && b.isFree(b.vx(), b.vy() + 0.6F - b.y() + y0, b.vz())) b.setDeltaMovement(b.vx(), 0.3F, b.vz());
    }

    private static void travelFallFlying(MotionBody b, float inX, float inY, float inZ) {
        if (b.onClimbable()) {   // 1.21.8: 사다리 등에 닿으면 공중 이동 뒤 활강을 끈다
            travelInAir(b, inX, inY, inZ);
            b.stopFallFlying();
            return;
        }
        double before = Math.sqrt(b.vx() * b.vx() + b.vz() * b.vz());
        double[] look = org.domi.furnace.server.block.Clip.viewVector(b.xRot(), b.yRot());
        double[] v = glide(b.vx(), b.vy(), b.vz(), look[0], look[2], b.xRot(), effectiveGravity(b));
        b.setDeltaMovement(v[0], v[1], v[2]);
        b.moveSelf(v[0], v[1], v[2]);
        if (!b.horizontalCollision()) return;
        float damage = crashDamage(before, Math.sqrt(b.vx() * b.vx() + b.vz() * b.vz()));
        if (damage > 0.0F) b.hitWallFallFlying(damage);
    }

    /** updateFallFlyingMovement. lx·lz 는 시선의 수평 성분, xRot 은 도 단위. */
    public static double[] glide(double vx, double vy, double vz, double lx, double lz, float xRot, double gravity) {
        float f = xRot * (float) (Math.PI / 180.0);
        double hl = Math.sqrt(lx * lx + lz * lz);
        double hv = Math.sqrt(vx * vx + vz * vz);
        double c = Math.cos(f);
        c *= c;
        vy += gravity * (-1.0 + c * 0.75);
        if (vy < 0.0 && hl > 0.0) {
            double d = vy * -0.1 * c;
            vx += lx * d / hl;
            vy += d;
            vz += lz * d / hl;
        }
        if (f < 0.0F && hl > 0.0) {
            double d = hv * -Mth.sin(f) * 0.04;
            vx += -lx * d / hl;
            vy += d * 3.2;
            vz += -lz * d / hl;
        }
        if (hl > 0.0) {
            vx += (lx / hl * hv - vx) * 0.1;
            vz += (lz / hl * hv - vz) * 0.1;
        }
        return new double[] {vx * (double) 0.99F, vy * (double) 0.98F, vz * (double) 0.99F};
    }

    /** 벽에 부딪힌 피해: (앞 수평 속력 − 뒤 수평 속력) × 10 − 3. 0 이하면 없음. */
    public static float crashDamage(double speedBefore, double speedAfter) { return (float) ((speedBefore - speedAfter) * 10.0 - 3.0); }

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

    /** LivingEntity.getFluidFallingAdjustedMovement 의 y. */
    static double fluidFallingAdjustedY(MotionBody b, double gravity, boolean falling, double my) {
        if (gravity == 0.0 || b.isSprinting()) return my;
        if (falling && Math.abs(my - 0.005) >= 0.003 && Math.abs(my - gravity / 16.0) < 0.003) return -0.003;
        return my - gravity / 16.0;
    }
}
