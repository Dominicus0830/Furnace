// 바닐라 WalkAnimationState: 걷기 애니메이션의 속도(이전·지금)와 누적 위치. 서버에서는 LivingEntity.calculateEntityAnimation 이 갱신한다.
package org.domi.furnace.server.entity;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.WalkAnimationState")
public final class WalkAnimationState {
    private float speedOld;
    private float speed;
    private float position;

    public void setSpeed(float v) { speed = v; }

    /** update(target, factor): 이전 속도를 남기고 속도를 목표 쪽으로 factor 만큼 끌어당긴 뒤 위치에 더한다. */
    public void update(float target, float factor) {
        speedOld = speed;
        speed += (target - speed) * factor;
        position += speed;
    }

    public float speed() { return speed; }

    /** speed(partialTick): 이전 속도와 지금 속도 사이 보간. */
    public float speed(float partialTick) { return org.domi.furnace.server.entity.ai.control.Mth.lerp(partialTick, speedOld, speed); }

    public float position() { return position; }

    /** position(partialTick): 위치에서 (1 − partialTick)·속도를 뺀다. */
    public float position(float partialTick) { return position - speed * (1.0F - partialTick); }

    public boolean isMoving() { return speed > 1.0E-5F; }
}
