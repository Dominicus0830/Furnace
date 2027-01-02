// 바닐라 GroundPathNavigation: 걷는 몹의 길찾기 — WalkNodeEvaluator, 문 통과 허용, 목표 칸을 땅으로 보정.
package org.domi.furnace.server.entity.ai.navigation;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Targetable;
import org.domi.furnace.server.entity.Mob;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.ai.navigation.GroundPathNavigation")
public class GroundPathNavigation extends PathNavigation {
    private boolean avoidSun;

    public GroundPathNavigation(Mob mob, ChunkLevel level) { super(mob, level); }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        nodeEvaluator = new WalkNodeEvaluator();
        return new PathFinder(nodeEvaluator, maxVisitedNodes);
    }

    private boolean canPathToTargetsBelowSurface;

    public void setCanPathToTargetsBelowSurface(boolean can) { canPathToTargetsBelowSurface = can; }

    @Override
    protected boolean canUpdatePath() { return mob.onGround() || mob.isInLiquid() || mob.isPassenger(); }

    @Override
    protected double[] getTempMobPos() { return new double[] {mob.x(), getSurfaceY(), mob.z()}; }

    @Override
    public Path createPath(Pos target, int accuracy) {
        if (canPathToTargetsBelowSurface) return super.createPath(target, accuracy);   // 1.21.9: 땅 표면으로 옮기지 않는다
        int s = level.getBlockState(target);
        if (B.isAir(s)) {
            Pos below = target.below();
            while (below.y() > level.minBuildHeight() && B.isAir(level.getBlockState(below))) below = below.below();
            if (below.y() > level.minBuildHeight()) return super.createPath(below.above(), accuracy);
            below = new Pos(below.x(), target.y() + 1, below.z());   // 1.21.3: 아래에 바닥이 없으면 목표 바로 위부터 위로 훑는다
            while (below.y() < level.maxBuildHeight() && B.isAir(level.getBlockState(below))) below = below.above();
            target = below;
        }
        if (!B.isSolid(level.getBlockState(target))) return super.createPath(target, accuracy);
        Pos above = target.above();
        while (above.y() < level.maxBuildHeight() && B.isSolid(level.getBlockState(above))) above = above.above();
        return super.createPath(above, accuracy);
    }

    @Override
    public Path createPath(Targetable target, int accuracy) { return follow(target, () -> createPath(target.blockPosition(), accuracy)); }

    private int getSurfaceY() {
        if (mob.isInWater() && canFloat()) {
            int y = mob.blockY();
            int s = level.getBlockState(new Pos((int) Math.floor(mob.x()), y, (int) Math.floor(mob.z())));
            int n = 0;
            while (B.is(s, "minecraft:water")) {
                s = level.getBlockState(new Pos((int) Math.floor(mob.x()), ++y, (int) Math.floor(mob.z())));
                if (++n > 16) return mob.blockY();
            }
            return y;
        }
        return (int) Math.floor(mob.y() + 0.5);
    }

    @Override
    protected void trimPath() {
        super.trimPath();
        if (avoidSun) {
            if (level.canSeeSky(new org.domi.furnace.server.block.Pos((int) Math.floor(mob.x()), (int) Math.floor(mob.y() + 0.5), (int) Math.floor(mob.z())))) return;
            if (path != null) {
                for (int i = 0; i < path.getNodeCount(); i++) {
                    Node n = path.getNode(i);
                    if (level.canSeeSky(new org.domi.furnace.server.block.Pos(n.x, n.y, n.z))) {
                        path.truncateNodes(i);
                        return;
                    }
                }
            }
        }
    }

    public void setAvoidSun(boolean v) { avoidSun = v; }

    public void setCanOpenDoors(boolean v) { nodeEvaluator.setCanOpenDoors(v); }

    public boolean canOpenDoors() { return nodeEvaluator.canOpenDoors(); }

    public void setCanWalkOverFences(boolean v) { nodeEvaluator.setCanWalkOverFences(v); }
}
