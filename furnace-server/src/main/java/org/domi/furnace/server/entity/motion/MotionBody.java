package org.domi.furnace.server.entity.motion;

import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;

/**
 * 바닐라 LivingEntity.travel 이 읽고 쓰는 몸 상태. 몹({@code LivingEntity} 의 안쪽 어댑터)과 플레이어 물리 그림자가 함께 쓴다
 * (설계 furnace/designs/player-server-velocity-2026-12-04.md 4장 1단계). 메서드마다 바닐라 이름을 주석으로 단다.
 */
public interface MotionBody {
    ChunkLevel level();

    /** getY. */
    double y();

    /** getYRot. */
    float yRot();

    /** getXRot. */
    float xRot();

    double vx();

    double vy();

    double vz();

    void setDeltaMovement(double x, double y, double z);

    void addDeltaMovement(double x, double y, double z);

    /** move(MoverType.SELF, (dx, dy, dz)): 충돌·착지·블록 안 효과까지 — 속도와 자리, 충돌 상태가 바뀐다. */
    void moveSelf(double dx, double dy, double dz);

    boolean onGround();

    boolean horizontalCollision();

    /** LivingEntity.jumping. */
    boolean jumping();

    /** LivingEntity.getSpeed(): 지면 이동 속도(speed 필드). */
    float speed();

    boolean isSprinting();

    boolean isInWater();

    boolean isInLava();

    boolean isAffectedByFluids();

    /** Mob.canStandOnFluid(지금 칸의 유체) — 몹이 아니면 거짓. */
    boolean canStandOnFluidHere();

    /** getFluidHeight(물 또는 용암). */
    double fluidHeight(boolean water);

    double getFluidJumpThreshold();

    float getWaterSlowDown();

    double attributeValue(Attribute a);

    boolean hasEffect(MobEffect e);

    MobEffectInstance getEffect(MobEffect e);

    boolean isNoGravity();

    /** 공유 플래그 7. */
    boolean isFallFlying();
    /** 활강을 끈다(사다리 등에 닿았을 때). */
    void stopFallFlying();

    /** FlyingAnimal 인가: 공중에서 세로 속도도 가로와 같은 비율로 줄어든다. */
    boolean isFlyingAnimal();

    /** handleFallFlyingCollisions 의 피해 몫: 떨어진 소리와 fly_into_wall 피해. */
    void hitWallFallFlying(float damage);

    /** LivingEntity.shouldDiscardFriction. */
    boolean shouldDiscardFriction();

    /** handleOnClimbable 의 웅크림 갈래: 플레이어가 웅크렸고 발 칸이 비계가 아니면 사다리에서 미끄러지지 않는다(몹은 늘 거짓). */
    boolean suppressSlidingDownLadder();

    /** getInBlockState 가 가루눈이고 canEntityWalkOnPowderSnow(this) — 가루눈을 걸어 오르는 몸(가죽 장화·powder_snow_walkable_mobs). */
    boolean inWalkablePowderSnow();

    /** onClimbable — 바닐라처럼 마지막으로 매달린 칸을 기록하는 부수 효과가 있다. */
    boolean onClimbable();

    void resetFallDistance();

    Pos getBlockPosBelowThatAffectsMyMovement();

    /** Entity.isFree(dx, dy, dz): 옮긴 상자에 충돌이 없고 액체도 없다. */
    boolean isFree(double dx, double dy, double dz);
}
