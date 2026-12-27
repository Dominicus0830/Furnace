// 바닐라 PathfinderMob: 길을 찾는 몹 — 칸의 걷기 선호도(getWalkTargetValue)와 맞았을 때 반응.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.PathfinderMob")
public abstract class PathfinderMob extends Mob {

    /** Paper: MoveToBlockGoal 이 향하는 칸(활성 범위 면역 검사 — 벌). 결과에는 쓰지 않는다. */
    org.domi.furnace.server.block.Pos movingTarget;

    public org.domi.furnace.server.block.Pos movingTarget() { return movingTarget; }

    public void setMovingTarget(org.domi.furnace.server.block.Pos p) { movingTarget = p; }

    protected PathfinderMob(EntityType type, ChunkLevel level, int id) { super(type, level, id); }

    /** getWalkTargetValue(pos): 클수록 가고 싶은 칸. 기본 0. */
    public float getWalkTargetValue(Pos pos) { return getWalkTargetValue(pos, level); }

    public float getWalkTargetValue(Pos pos, ChunkLevel level) { return 0.0F; }

    /** PathfinderMob.checkSpawnRules: 걷기 선호도가 음수가 아닌 칸. */
    @Override
    public boolean checkSpawnRules(ChunkLevel level, org.domi.furnace.server.entity.spawn.SpawnReason reason) { return getWalkTargetValue(blockPosition(), level) >= 0.0F; }

    /** PathfinderMob.tickLeash: 붙잡은 쪽 둘레 5칸으로 제한하고, 10칸 넘으면 끊고, 6칸 넘으면 당기고, 가까우면 그쪽으로 걷는다. */
    @Override
    protected void leashTick() {
        super.leashTick();
        Rider holder = leashHolderHere();
        if (holder == null) return;
        restrictTo(new Pos((int) Math.floor(holder.x()), (int) Math.floor(holder.y()), (int) Math.floor(holder.z())), 5);
        float f = distanceTo(this, holder);
        float max = (float) level.game().d(org.domi.furnace.server.config.game.GameKeys.MAX_LEASH_DISTANCE);   // Paper misc.max-leash-distance
        if (this instanceof TamableAnimal t && t.isInSittingPose()) {
            if (f > max) unleash(org.domi.furnace.api.event.entity.UnleashReason.DISTANCE, true, true);
            return;
        }
        onLeashDistance(f);
        if (f > max) {
            if (unleash(org.domi.furnace.api.event.entity.UnleashReason.DISTANCE, true, true)) goalSelector.disableControlFlag(org.domi.furnace.server.entity.ai.Goal.Flag.MOVE);
        } else if (f > 6.0F) {
            double dx = (holder.x() - x()) / f, dy = (holder.y() - y()) / f, dz = (holder.z() - z()) / f;
            setDeltaMovement(vx() + Math.copySign(dx * dx * 0.4, dx), vy() + Math.copySign(dy * dy * 0.4, dy), vz() + Math.copySign(dz * dz * 0.4, dz));
            checkSlowFallDistance();
        } else if (shouldStayCloseToLeashHolder()) {
            goalSelector.enableControlFlag(org.domi.furnace.server.entity.ai.Goal.Flag.MOVE);
            double dx = holder.x() - x(), dy = holder.y() - y(), dz = holder.z() - z();
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz), sc = Math.max(f - 2.0F, 0.0F);
            if (len < 1.0E-4) dx = dy = dz = 0.0;   // Vec3.normalize
            else {
                dx = dx / len * sc;
                dy = dy / len * sc;
                dz = dz / len * sc;
            }
            getNavigation().moveTo(x() + dx, y() + dy, z() + dz, followLeashSpeed());
        }
    }

    /** 끈에 매인 동안 붙잡은 쪽과의 거리로 틱마다 불린다(말은 풀 뜯기를 멈추고 낙타는 일어난다). */
    protected void onLeashDistance(float dist) {}

    protected boolean shouldStayCloseToLeashHolder() { return true; }

    protected double followLeashSpeed() { return 1.0; }
}
