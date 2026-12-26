// 바닐라 DefaultRandomPos: 일반 무작위 목표. 뽑은 칸을 옮기지 않고 범위 밖·제한 구역 밖·불안정한 바닥·비용이 붙는 칸(고체 속 포함)만 버린다.
package org.domi.furnace.server.entity.ai.util;

import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.PathfinderMob;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.ai.util.DefaultRandomPos")
public final class DefaultRandomPos {
    private DefaultRandomPos() { }

    private static RandomPos.Rand rand(PathfinderMob mob) {
        var r = mob.random();
        return new RandomPos.Rand() {
            public int nextInt(int b) { return r.nextInt(b); }
            public float nextFloat() { return r.nextFloat(); }
            public double nextDouble() { return r.nextDouble(); }
        };
    }

    public static double[] getPos(PathfinderMob mob, int horizontal, int vertical) {
        boolean restrict = GoalUtils.mobRestricted(mob, horizontal);
        var rand = rand(mob);
        return RandomPos.generateRandomPos(mob, () -> {
            Pos rel = RandomPos.generateRandomDirection(rand, horizontal, vertical);
            return generateRandomPosTowardDirection(mob, horizontal, restrict, rel);
        });
    }

    public static double[] getPosTowards(PathfinderMob mob, int horizontal, int vertical, double[] towards, double maxAngle) {
        return getPosInDirection(mob, horizontal, vertical, towards[0] - mob.x(), towards[2] - mob.z(), maxAngle);
    }

    public static double[] getPosAway(PathfinderMob mob, int horizontal, int vertical, double[] from) {
        return getPosInDirection(mob, horizontal, vertical, mob.x() - from[0], mob.z() - from[2], (float) (Math.PI / 2));
    }

    private static double[] getPosInDirection(PathfinderMob mob, int horizontal, int vertical, double dirX, double dirZ, double maxAngle) {
        boolean restrict = GoalUtils.mobRestricted(mob, horizontal);
        var rand = rand(mob);
        return RandomPos.generateRandomPos(mob, () -> {
            Pos rel = RandomPos.generateRandomDirectionWithinRadians(rand, horizontal, vertical, 0, dirX, dirZ, maxAngle);
            return rel == null ? null : generateRandomPosTowardDirection(mob, horizontal, restrict, rel);
        });
    }

    private static Pos generateRandomPosTowardDirection(PathfinderMob mob, int range, boolean restrict, Pos rel) {
        Pos p = RandomPos.generateRandomPosTowardDirection(mob, range, rand(mob), rel);
        return !GoalUtils.isOutsideLimits(p, mob) && !GoalUtils.isRestricted(restrict, mob, p) && !GoalUtils.isNotStable(mob.getNavigation(), p)
                && !GoalUtils.hasMalus(mob, p) ? p : null;
    }
}
