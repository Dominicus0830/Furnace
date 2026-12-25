package org.domi.furnace.compat.nms;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.WalkAnimationState;

/**
 * 바닐라 {@code LivingEntity.walkAnimation}(2026-12-19): 월드에 있는 생물의 걷기 애니메이션 상태(이전 속도·속도·위치)는 서버 생물이 들고 있고
 * (서버가 {@code calculateEntityAnimation} 으로 갱신한다), 이 보기는 공개 메서드를 전부 그 서버 상태로 넘긴다({@code EntityEdit.OnWalk}).
 * 생성자는 껍데기의 Paper 몸통이고 비공개 칸은 쓰지 않는다. 월드 밖 생물은 서버 상태가 없어 UnsupportedNmsCall(다른 생물 보기와 같다).
 */
public final class NmsLinkedWalkAnimation extends WalkAnimationState {

    private final LivingEntity entity;

    public NmsLinkedWalkAnimation(LivingEntity entity) {
        super();
        this.entity = entity;
    }

    private Object edit(String what, String op, float a, float b) { return entity.furnaceWalkEdit("WalkAnimationState#" + what, op, a, b); }

    @Override
    public void setSpeed(float speed) { edit("setSpeed", "setSpeed", speed, 0.0F); }

    @Override
    public void update(float target, float factor, float scale) { entity.furnaceWalkEdit("WalkAnimationState#update", "update", target, factor, scale); }

    @Override
    public void stop() { edit("stop", "stop", 0.0F, 0.0F); }

    @Override
    public float speed() { return (Float) edit("speed", "speed", 0.0F, 0.0F); }

    @Override
    public float speed(float partialTick) { return (Float) edit("speed", "speedPartial", partialTick, 0.0F); }

    @Override
    public float position() { return (Float) edit("position", "position", 0.0F, 0.0F); }

    @Override
    public float position(float partialTick) { return (Float) edit("position", "positionPartial", partialTick, 0.0F); }

    @Override
    public boolean isMoving() { return (Boolean) edit("isMoving", "moving", 0.0F, 0.0F); }
}
