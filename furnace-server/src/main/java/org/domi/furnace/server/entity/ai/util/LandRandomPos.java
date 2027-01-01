// 바닐라 LandRandomPos: 땅 위의 무작위 걷기 목표. 뽑은 칸이 고체 속이면 위로 올리고(movePosUpOutOfSolid), 물이거나 비용이 붙는 칸은 버린다.
package org.domi.furnace.server.entity.ai.util;

import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.PathfinderMob;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.ai.util.LandRandomPos")
public final class LandRandomPos {
    private LandRandomPos() { }

    private static RandomPos.Rand rand(PathfinderMob mob) {
        var r = mob.random();
        return new RandomPos.Rand() {
            public int nextInt(int b) { return r.nextInt(b); }
            public float nextFloat() { return r.nextFloat(); }
            public double nextDouble() { return r.nextDouble(); }
        };
    }

    public static double[] getPos(PathfinderMob mob, int horizontal, int vertical) { return getPos(mob, horizontal, vertical, mob::getWalkTargetValue); }

    /** getPos(mob, h, v, weight): 걷기 선호도 대신 weight 로 고른다(GoToClosestVillage 등). */
    public static double[] getPos(PathfinderMob mob, int horizontal, int vertical, java.util.function.ToDoubleFunction<Pos> weight) {
        boolean restrict = GoalUtils.mobRestricted(mob, horizontal);
        var rand = rand(mob);
        return RandomPos.generateRandomPos(() -> {
            Pos rel = RandomPos.generateRandomDirection(rand, horizontal, vertical);
            Pos p = generateRandomPosTowardDirection(mob, horizontal, restrict, rel);
            return p == null ? null : movePosUpOutOfSolid(mob, p);
        }, weight);
    }

    public static double[] getPosTowards(PathfinderMob mob, int horizontal, int vertical, double[] towards) {
        return getPosInDirection(mob, horizontal, vertical, towards[0] - mob.x(), towards[2] - mob.z(), GoalUtils.mobRestricted(mob, horizontal));
    }

    public static double[] getPosAway(PathfinderMob mob, int horizontal, int vertical, double[] from) {
        return getPosInDirection(mob, horizontal, vertical, mob.x() - from[0], mob.z() - from[2], GoalUtils.mobRestricted(mob, horizontal));
    }

    private static double[] getPosInDirection(PathfinderMob mob, int horizontal, int vertical, double dirX, double dirZ, boolean restrict) {
        var rand = rand(mob);
        return RandomPos.generateRandomPos(mob, () -> {
            Pos rel = RandomPos.generateRandomDirectionWithinRadians(rand, horizontal, vertical, 0, dirX, dirZ, (float) (Math.PI / 2));
            if (rel == null) return null;
            Pos p = generateRandomPosTowardDirection(mob, horizontal, restrict, rel);
            return p == null ? null : movePosUpOutOfSolid(mob, p);
        });
    }

    public static Pos movePosUpOutOfSolid(PathfinderMob mob, Pos pos) {
        pos = RandomPos.moveUpOutOfSolid(pos, mob.level().maxBuildHeight(), p -> GoalUtils.isSolid(mob, p));
        return !GoalUtils.isWater(mob, pos) && !GoalUtils.hasMalus(mob, pos) ? pos : null;
    }

    static Pos generateRandomPosTowardDirection(PathfinderMob mob, int range, boolean restrict, Pos rel) {
        Pos p = RandomPos.generateRandomPosTowardDirection(mob, range, rand(mob), rel);
        return !GoalUtils.isOutsideLimits(p, mob) && !GoalUtils.isRestricted(restrict, mob, p) && !GoalUtils.isNotStable(mob.getNavigation(), p) ? p : null;
    }
}
