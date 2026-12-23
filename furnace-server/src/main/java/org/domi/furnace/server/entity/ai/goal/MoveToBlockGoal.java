// 바닐라 MoveToBlockGoal: 가까운 목표 칸을 찾아 걸어가 도착하면 머문다(서브클래스가 isValidTarget 정의).
package org.domi.furnace.server.entity.ai.goal;

import java.util.EnumSet;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.PathfinderMob;
import org.domi.furnace.server.entity.ai.Goal;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.ai.goal.MoveToBlockGoal")
public abstract class MoveToBlockGoal extends Goal {
    protected final PathfinderMob mob;
    public final double speedModifier;
    protected int nextStartTick;
    protected int tryTicks;
    private int maxStayTicks;
    protected Pos blockPos = new Pos(0, 0, 0);
    private boolean reachedTarget;
    private final int searchRange;
    private final int verticalSearchRange;
    protected int verticalSearchStart;

    public MoveToBlockGoal(PathfinderMob mob, double speed, int range) { this(mob, speed, range, 1); }

    public MoveToBlockGoal(PathfinderMob mob, double speed, int range, int vRange) {
        this.mob = mob;
        this.speedModifier = speed;
        this.searchRange = range;
        this.verticalSearchStart = 0;
        this.verticalSearchRange = vRange;
        setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        if (nextStartTick > 0) {
            nextStartTick--;
            return false;
        }
        nextStartTick = nextStartTick(mob);
        return findNearestBlock();
    }

    protected int nextStartTick(PathfinderMob mob) { return reducedTickDelay(200 + mob.random().nextInt(200)); }

    @Override
    public boolean canContinueToUse() { return tryTicks >= -maxStayTicks && tryTicks <= 1200 && isValidTarget(mob.level(), blockPos); }

    @Override
    public void start() {
        moveMobToBlock();
        tryTicks = 0;
        maxStayTicks = mob.random().nextInt(mob.random().nextInt(1200) + 1200) + 1200;
    }

    protected void moveMobToBlock() { mob.getNavigation().moveTo(blockPos.x() + 0.5, blockPos.y() + 1, blockPos.z() + 0.5, speedModifier); }

    public double acceptedDistance() { return 1.0; }

    protected Pos getMoveToTarget() { return blockPos.above(); }

    @Override
    public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void tick() {
        Pos target = getMoveToTarget();
        double cx = target.x() + 0.5 - mob.x(), cy = target.y() + 0.5 - mob.y(), cz = target.z() + 0.5 - mob.z();
        if (!(cx * cx + cy * cy + cz * cz < acceptedDistance() * acceptedDistance())) {
            reachedTarget = false;
            tryTicks++;
            if (shouldRecalculatePath()) mob.getNavigation().moveTo(target.x() + 0.5, target.y(), target.z() + 0.5, speedModifier);
        } else {
            reachedTarget = true;
            tryTicks--;
        }
    }

    public boolean shouldRecalculatePath() { return tryTicks % 40 == 0; }

    protected boolean isReachedTarget() { return reachedTarget; }

    /** Paper: 멈추면 향하던 칸을 지운다(활성 범위 면역 검사만 읽는다). Paper 는 blockPos 도 0 으로 되돌리지만 결과가 바뀔 수 있어 따르지 않는다. */
    @Override
    public void stop() {
        super.stop();
        mob.setMovingTarget(null);
    }

    protected boolean findNearestBlock() {
        int r = searchRange, v = verticalSearchRange;
        Pos origin = mob.blockPosition();
        java.util.function.IntPredicate wanted = targetStates();
        org.domi.furnace.server.block.SectionMask mask = null;
        if (wanted != null) {   // 목표 블록이 없는 구역은 칸을 읽지 않는다(좀비의 거북 알 찾기는 15,463칸)
            mask = mob.level().sectionsMaybeHaving(wanted, origin.x() - r + 1, origin.y() + Math.min(verticalSearchStart, -v) - 1, origin.z() - r + 1,
                    origin.x() + r - 1, origin.y() + Math.max(verticalSearchStart, v) - 1, origin.z() + r - 1);
            if (mask == null) return false;
        }
        for (int k = verticalSearchStart; k <= v; k = k > 0 ? -k : 1 - k) {
            for (int l = 0; l < r; l++) {
                for (int i1 = 0; i1 <= l; i1 = i1 > 0 ? -i1 : 1 - i1) {
                    for (int j1 = i1 < l && i1 > -l ? l : 0; j1 <= l; j1 = j1 > 0 ? -j1 : 1 - j1) {
                        if (mask != null && !mask.at(origin.x() + i1, origin.y() + k - 1, origin.z() + j1)) continue;
                        Pos p = new Pos(origin.x() + i1, origin.y() + k - 1, origin.z() + j1);
                        if (mob.isWithinRestriction(p) && isValidTarget(mob.level(), p)) {
                            blockPos = p;
                            mob.setMovingTarget(p);   // Paper EAR(활성 범위 면역 검사만 읽는다)
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    protected abstract boolean isValidTarget(BlockLevel level, Pos pos);

    /**
     * {@link #isValidTarget} 이 참이려면 그 칸의 상태가 꼭 만족해야 하는 조건(더 넓어도 된다), 없으면 null. 조건이 거짓인 칸에서 isValidTarget 은
     * 늘 거짓이고 아무것도 바꾸지 않아야 한다 — 그런 구역은 묻지 않고 건너뛴다.
     */
    protected java.util.function.IntPredicate targetStates() { return null; }
}
