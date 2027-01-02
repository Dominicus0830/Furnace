// 바닐라 PathNavigation: 경로를 만들고(createPath), 몹이 노드를 따라가게 이동 제어에 목표 점을 준다(tick). 막힘/시간 초과 감지와 다시 계산.
package org.domi.furnace.server.entity.ai.navigation;

import java.util.Set;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Targetable;
import org.domi.furnace.server.entity.Mob;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.ai.navigation.PathNavigation")
public abstract class PathNavigation {
    private static final int MAX_TIME_RECOMPUTE = 20;
    private static final int STUCK_CHECK_INTERVAL = 100;
    private static final float STUCK_THRESHOLD_DISTANCE_FACTOR = 0.25F;

    protected final Mob mob;
    /** 몹이 다른 region 레벨로 넘어가면 setLevel 로 바뀐다(옛 레벨은 다른 스레드 소유 — 읽으면 안 된다). */
    protected ChunkLevel level;
    protected Path path;
    protected double speedModifier;
    protected int tick;
    protected int lastStuckCheck;
    protected double[] lastStuckCheckPos = {0, 0, 0};
    protected Pos timeoutCachedNode = Pos.ZERO;
    protected long timeoutTimer;
    protected long lastTimeoutCheck;
    protected double timeoutLimit;
    protected float maxDistanceToWaypoint = 0.5F;
    protected boolean hasDelayedRecomputation;
    protected long timeLastRecompute;
    protected NodeEvaluator nodeEvaluator;
    private Pos targetPos;
    private int reachRange;
    private float maxVisitedNodesMultiplier = 1.0F;
    private final PathFinder pathFinder;
    private float requiredPathLength = 16.0F;
    private boolean isStuck;

    public PathNavigation(Mob mob, ChunkLevel level) {
        this.mob = mob;
        this.level = level;
        int maxVisited = (int) Math.floor(mob.attributes().baseValue(Attribute.FOLLOW_RANGE) * 16.0);
        this.pathFinder = createPathFinder(maxVisited);
    }

    /** 몹의 레벨이 바뀌었다(region 핸드오프). 진행 중 길은 옛 레벨 기준이라 버리지 않고 그대로 따라간다. */
    public void setLevel(ChunkLevel level) { this.level = level; }

    public void resetMaxVisitedNodesMultiplier() { maxVisitedNodesMultiplier = 1.0F; }

    public void setMaxVisitedNodesMultiplier(float m) { maxVisitedNodesMultiplier = m; }

    public Pos getTargetPos() { return targetPos; }

    private float getMaxPathLength() { return Math.max((float) mob.attributeValue(Attribute.FOLLOW_RANGE), requiredPathLength); }

    public void setRequiredPathLength(float length) {
        requiredPathLength = length;
        updatePathfinderMaxVisitedNodes();
    }

    public void updatePathfinderMaxVisitedNodes() { pathFinder.setMaxVisitedNodes((int) Math.floor(getMaxPathLength() * 16.0F)); }

    protected abstract PathFinder createPathFinder(int maxVisitedNodes);

    public void setSpeedModifier(double s) { speedModifier = s; }

    public void recomputePath() {
        if (level.gameTime() - timeLastRecompute > MAX_TIME_RECOMPUTE) {
            if (targetPos != null) {
                path = null;
                path = createPath(targetPos, reachRange);
                timeLastRecompute = level.gameTime();
                hasDelayedRecomputation = false;
                mob.pathChanged();
            }
        } else {
            hasDelayedRecomputation = true;
        }
    }

    public final Path createPath(double x, double y, double z, int accuracy) {
        return createPath(new Pos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)), accuracy);
    }

    public Path createPath(Set<Pos> targets, int accuracy) { return createPath(targets, 8, false, accuracy); }

    public Path createPath(Pos target, int accuracy) { return createPath(Set.of(target), 8, false, accuracy); }

    /** createPath(BlockPos, accuracy, followRange): 따라갈 거리를 몹 속성 대신 직접 준다. */
    public Path createPath(Pos target, int accuracy, int followRange) { return createPath(Set.of(target), 8, false, accuracy, (float) followRange); }

    /**
     * 몹이 한 자리에 선 채 블록이 바뀌지 않는 동안 길을 여러 번 찾는다 — 칸 판정을 한 번만 하도록 이어 쓴다. 플러그인이 끼어들 수 있으면
     * (길찾기 사건 처리기·칸 판정 훅) 따로따로 찾는다.
     */
    public void batch(Runnable searches) {
        if (level.gameEvents().listensToPathfind() || mob.pathTypeHook() != null) {
            searches.run();
            return;
        }
        NodeEvaluator e = nodeEvaluator;
        e.beginBatch();
        try {
            searches.run();
        } finally {
            e.endBatch();
        }
    }

    public Path createPath(Targetable target, int accuracy) { return follow(target, () -> createPath(Set.of(target.blockPosition()), 16, true, accuracy)); }

    /** 길을 만드는 동안 따라가는 대상을 적어 둔다 — EntityPathfindEvent 의 targetEntity. */
    protected final Path follow(Object target, java.util.function.Supplier<Path> make) {
        followed = target instanceof org.domi.furnace.server.entity.Rider r ? r : null;
        try {
            return make.get();
        } finally {
            followed = null;
        }
    }

    private org.domi.furnace.server.entity.Rider followed;

    protected Path createPath(Set<Pos> targets, int range, boolean above, int accuracy) {
        return createPath(targets, range, above, accuracy, getMaxPathLength());
    }

    protected Path createPath(Set<Pos> targets, int range, boolean above, int accuracy, float followRange) {
        if (targets.isEmpty()) return null;
        if (mob.y() < level.minBuildHeight()) return null;
        if (!canUpdatePath()) return null;
        if (path != null && !path.isDone() && targets.contains(targetPos)) return path;
        // Paper: 월드 경계 밖이거나 EntityPathfindEvent 가 막은 목적지는 빼고, 하나도 안 남으면 길이 없다
        Set<Pos> left = targets;
        for (Pos to : targets) {
            if (level.withinBorder(to) && level.gameEvents().entityPathfind(mob, to, followed)) continue;
            if (left == targets) left = new java.util.HashSet<>(targets);
            left.remove(to);
            if (left.isEmpty()) return null;
        }
        targets = left;
        Path p = pathFinder.findPath(level, mob, targets, followRange, accuracy, maxVisitedNodesMultiplier);
        if (p != null && p.getTarget() != null) {
            targetPos = p.getTarget();
            reachRange = accuracy;
            resetStuckTimeout();
        }
        return p;
    }

    public boolean moveTo(double x, double y, double z, double speed) { return moveTo(createPath(x, y, z, 1), speed); }

    public boolean moveTo(double x, double y, double z, int accuracy, double speed) { return moveTo(createPath(x, y, z, accuracy), speed); }

    public boolean moveTo(Targetable e, double speed) {
        Path p = createPath(e, 1);
        return p != null && moveTo(p, speed);
    }

    /** moveTo(Entity, speed) — 살아 있지 않은 엔티티(아이템)가 있는 칸을 향해. 땅 길찾기는 그 칸이 공중이면 아래 바닥으로 맞춘다(createPath 재정의). */
    /** createPath(Entity, accuracy): 대상 칸까지(범위 16, 위쪽 허용). */
    public Path createPathToEntity(org.domi.furnace.server.entity.Entity e, int accuracy) {
        return follow(e, () -> createPath(Set.of(e.blockPosition()), 16, true, accuracy));
    }

    public boolean moveToEntity(org.domi.furnace.server.entity.Entity e, double speed) {
        Path p = follow(e, () -> createPath(e.blockPosition(), 1));
        return p != null && moveTo(p, speed);
    }

    public boolean moveTo(Path newPath, double speed) {
        if (newPath == null) {
            path = null;
            return false;
        }
        if (!newPath.sameAs(path)) path = newPath;
        mob.pathChanged();   // 아래 손질(trimPath)이 끝 노드를 바꾸는 것까지 — 그 사이에 블록은 바뀌지 않는다
        if (isDone()) return false;
        trimPath();
        if (path.getNodeCount() <= 0) return false;
        speedModifier = speed;
        double[] p = getTempMobPos();
        lastStuckCheck = tick;
        lastStuckCheckPos = p;
        return true;
    }

    public Path getPath() { return path; }

    public void tick() {
        tick++;
        if (hasDelayedRecomputation) recomputePath();
        if (!isDone()) {
            if (canUpdatePath()) {
                followThePath();
            } else if (path != null && !path.isDone()) {
                double[] p = getTempMobPos();
                double[] q = path.getNextEntityPos(mob);
                if (p[1] > q[1] && !mob.onGround() && Math.floor(p[0]) == Math.floor(q[0]) && Math.floor(p[2]) == Math.floor(q[2])) path.advance();
            }
            if (!isDone()) {
                double[] q = path.getNextEntityPos(mob);
                mob.getMoveControl().setWantedPosition(q[0], getGroundY(q), q[2], speedModifier);
            }
        }
    }

    protected double getGroundY(double[] v) {
        Pos pos = new Pos((int) Math.floor(v[0]), (int) Math.floor(v[1]), (int) Math.floor(v[2]));
        return B.isAir(level.getBlockState(pos.below())) ? v[1] : WalkNodeEvaluator.getFloorLevel(level, pos);
    }

    protected void followThePath() {
        double[] pos = getTempMobPos();
        maxDistanceToWaypoint = mob.bbWidth() > 0.75F ? mob.bbWidth() / 2.0F : 0.75F - mob.bbWidth() / 2.0F;
        Pos next = path.getNextNodePos();
        double dx = Math.abs(mob.x() - (next.x() + 0.5)), dy = Math.abs(mob.y() - next.y()), dz = Math.abs(mob.z() - (next.z() + 0.5));
        boolean close = dx < maxDistanceToWaypoint && dz < maxDistanceToWaypoint && dy < 1.0;
        if (close || canCutCorner(path.getNextNode().type) && shouldTargetNextNodeInDirection(pos)) path.advance();
        doStuckDetection(pos);
    }

    private boolean shouldTargetNextNodeInDirection(double[] mobPos) {
        if (path.getNextNodeIndex() + 1 >= path.getNodeCount()) return false;
        Pos next = path.getNextNodePos();
        double[] nextCenter = {next.x() + 0.5, next.y(), next.z() + 0.5};
        if (!closerThan(mobPos, nextCenter, 2.0)) return false;
        if (canMoveDirectly(mobPos, path.getNextEntityPos(mob))) return true;
        Pos after = path.getNodePos(path.getNextNodeIndex() + 1);
        double[] afterCenter = {after.x() + 0.5, after.y(), after.z() + 0.5};
        double[] toNext = {nextCenter[0] - mobPos[0], nextCenter[1] - mobPos[1], nextCenter[2] - mobPos[2]};
        double[] toAfter = {afterCenter[0] - mobPos[0], afterCenter[1] - mobPos[1], afterCenter[2] - mobPos[2]};
        double a = lengthSqr(toNext), b = lengthSqr(toAfter);
        boolean closerAfter = b < a, veryClose = a < 0.5;
        if (!closerAfter && !veryClose) return false;
        double[] n1 = normalize(toNext), n2 = normalize(toAfter);
        return n2[0] * n1[0] + n2[1] * n1[1] + n2[2] * n1[2] < 0.0;
    }

    private static boolean closerThan(double[] a, double[] b, double d) {
        double dx = a[0] - b[0], dy = a[1] - b[1], dz = a[2] - b[2];
        return dx * dx + dy * dy + dz * dz < d * d;
    }

    private static double lengthSqr(double[] v) { return v[0] * v[0] + v[1] * v[1] + v[2] * v[2]; }

    private static double[] normalize(double[] v) {
        double len = Math.sqrt(lengthSqr(v));
        return len < 1.0E-5F ? new double[] {0, 0, 0} : new double[] {v[0] / len, v[1] / len, v[2] / len};
    }

    protected boolean canMoveDirectly(double[] a, double[] b) { return false; }

    protected void doStuckDetection(double[] pos) {
        if (tick - lastStuckCheck > STUCK_CHECK_INTERVAL) {
            float speed = mob.getSpeed() >= 1.0F ? mob.getSpeed() : mob.getSpeed() * mob.getSpeed();
            float dist = speed * 100.0F * STUCK_THRESHOLD_DISTANCE_FACTOR;
            double dx = pos[0] - lastStuckCheckPos[0], dy = pos[1] - lastStuckCheckPos[1], dz = pos[2] - lastStuckCheckPos[2];
            if (dx * dx + dy * dy + dz * dz < (double) (dist * dist)) {
                isStuck = true;
                stop();
            } else {
                isStuck = false;
            }
            lastStuckCheck = tick;
            lastStuckCheckPos = pos;
        }
        if (path != null && !path.isDone()) {
            Pos next = path.getNextNodePos();
            long now = level.gameTime();
            if (next.equals(timeoutCachedNode)) {
                timeoutTimer += now - lastTimeoutCheck;
            } else {
                timeoutCachedNode = next;
                double dx = pos[0] - (next.x() + 0.5), dy = pos[1] - next.y(), dz = pos[2] - (next.z() + 0.5);
                double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                timeoutLimit = mob.getSpeed() > 0.0F ? d / mob.getSpeed() * 20.0 : 0.0;
            }
            if (timeoutLimit > 0.0 && timeoutTimer > timeoutLimit * 3.0) timeoutPath();
            lastTimeoutCheck = now;
        }
    }

    private void timeoutPath() {
        resetStuckTimeout();
        stop();
    }

    private void resetStuckTimeout() {
        timeoutCachedNode = Pos.ZERO;
        timeoutTimer = 0L;
        timeoutLimit = 0.0;
        isStuck = false;
    }

    public boolean isDone() { return path == null || path.isDone(); }

    public boolean isInProgress() { return !isDone(); }

    public void stop() { path = null; }

    protected abstract double[] getTempMobPos();

    protected abstract boolean canUpdatePath();

    /** 경로 노드 손질(솥은 한 칸 위로). */
    protected void trimPath() {
        if (path == null) return;
        for (int i = 0; i < path.getNodeCount(); i++) {
            Node n = path.getNode(i);
            Node next = i + 1 < path.getNodeCount() ? path.getNode(i + 1) : null;
            int s = level.getBlockState(new Pos(n.x, n.y, n.z));
            if (B.isTag(s, "minecraft:cauldrons")) {
                path.replaceNode(i, n.cloneAndMove(n.x, n.y + 1, n.z));
                if (next != null && n.y >= next.y) path.replaceNode(i + 1, next.cloneAndMove(next.x, n.y + 1, next.z));
            }
        }
    }

    protected boolean canCutCorner(PathType t) { return t != PathType.DANGER_FIRE && t != PathType.DANGER_OTHER && t != PathType.WALKABLE_DOOR; }

    public boolean isStableDestination(Pos pos) {
        Pos below = pos.below();
        return B.isFullOcclusion(level.getBlockState(below));
    }

    public void setCanOpenDoors(boolean v) { nodeEvaluator.setCanOpenDoors(v); }

    /** canNavigateGround: 땅 위를 걷는 길찾기인가. */
    public abstract boolean canNavigateGround();

    public NodeEvaluator getNodeEvaluator() { return nodeEvaluator; }

    public void setCanFloat(boolean v) { nodeEvaluator.setCanFloat(v); }

    public boolean canFloat() { return nodeEvaluator.canFloat(); }

    /**
     * {@link #shouldRecomputePath} 가 참일 수 있는 공 {x, y, z, 반지름}, 어디서도 참일 수 없으면 null. 반지름은 지나온 노드를 빼지 않아 넉넉하다 —
     * 길을 따라가는 것({@link Path#advance})은 이 범위를 넓히지 않는다. 계산식은 shouldRecomputePath 와 같이 고친다.
     */
    public final double[] recomputeReach() {
        if (hasDelayedRecomputation || path == null || path.getNodeCount() == 0) return null;
        Node end = path.getEndNode();
        return new double[] {(end.x + mob.x()) / 2.0, (end.y + mob.y()) / 2.0, (end.z + mob.z()) / 2.0, path.getNodeCount()};
    }

    public boolean shouldRecomputePath(Pos pos) {
        if (hasDelayedRecomputation) return false;
        if (path != null && !path.isDone() && path.getNodeCount() != 0) {
            Node end = path.getEndNode();
            double mx = (end.x + mob.x()) / 2.0, my = (end.y + mob.y()) / 2.0, mz = (end.z + mob.z()) / 2.0;
            double dx = pos.x() + 0.5 - mx, dy = pos.y() + 0.5 - my, dz = pos.z() + 0.5 - mz;
            double r = path.getNodeCount() - path.getNextNodeIndex();
            return dx * dx + dy * dy + dz * dz < r * r;   // closerToCenterThan(mid, size)
        }
        return false;
    }

    public float getMaxDistanceToWaypoint() { return maxDistanceToWaypoint; }

    public boolean isStuck() { return isStuck; }
}
