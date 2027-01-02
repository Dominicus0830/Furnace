// 바닐라 CollectingNeighborUpdater: 처음 요청은 바로 실행하고, 실행 중에 생긴 요청은 층마다 모아 요청 순서대로 스택에 올려
// 깊이 우선으로 처리한다. 한 연쇄의 전체 요청 수는 max-chained-neighbor-updates(기본 1000000, 음수면 무제한)로 자른다.
// 처음 요청은 상자에 담아 스택에 올리지 않고 바로 실행한다 — 대부분은 새 요청을 만들지 않고 끝나서, 한 번에 수만 칸을 바꿀 때 칸마다 여남은 개씩
// 만들던 객체가 없어진다. 실행 순서와 요청 수 세기는 스택에 올렸을 때와 같다.
package org.domi.furnace.server.block;

import java.util.ArrayDeque;
import java.util.ArrayList;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.FeatureFlags;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@VanillaPort("net.minecraft.world.level.redstone.CollectingNeighborUpdater")
public final class NeighborUpdater {

    private static final Logger log = LoggerFactory.getLogger(NeighborUpdater.class);

    /** 바닐라 Block.UPDATE_SKIP_SHAPE_UPDATE_ON_WIRE: 레드스톤 선에는 모양 갱신을 하지 않는다(실험 기능의 선 계산이 쓴다). */
    public static final int SKIP_SHAPE_UPDATE_ON_WIRE = 128;
    private static final int REDSTONE_WIRE = B.id("redstone_wire");

    private interface Entry {
        /** 한 걸음 실행. 더 할 것이 있으면 true. */
        boolean runNext(BlockLevel level);

        /** 디버그 구독(neighbor_updates): 이 요청이 갱신하는 칸들. */
        void forEachUpdatedPos(java.util.function.Consumer<Pos> out);
    }

    private record ShapeUpdate(int dir, int neighborState, Pos pos, Pos neighborPos, int flags, int recursionLeft) implements Entry {
        public void forEachUpdatedPos(java.util.function.Consumer<Pos> out) { out.accept(pos); }

        public boolean runNext(BlockLevel level) {
            executeShapeUpdate(level, dir, neighborState, pos, neighborPos, flags, recursionLeft);
            return false;
        }
    }

    private record SimpleNeighborUpdate(Pos pos, int block, Orientation orientation) implements Entry {
        public void forEachUpdatedPos(java.util.function.Consumer<Pos> out) { out.accept(pos); }

        public boolean runNext(BlockLevel level) {
            executeUpdate(level, level.getBlockState(pos), pos, block, orientation, false, pos);   // 실행 때 읽는다
            return false;
        }
    }

    private record FullNeighborUpdate(int state, Pos pos, int block, Orientation orientation, boolean moved) implements Entry {
        public void forEachUpdatedPos(java.util.function.Consumer<Pos> out) { out.accept(pos); }

        public boolean runNext(BlockLevel level) {
            executeUpdate(level, state, pos, block, orientation, moved, pos);   // 요청 때 잡은 상태
            return false;
        }
    }

    private static final class MultiNeighborUpdate implements Entry {
        private final Pos sourcePos;
        private final int sourceBlock;
        private final int skip;
        private Orientation orientation;
        private int idx;

        /** from: 이어 갈 차례(처음이면 0). */
        MultiNeighborUpdate(Pos sourcePos, int sourceBlock, int skip, Orientation orientation, int from) {
            this.sourcePos = sourcePos;
            this.sourceBlock = sourceBlock;
            this.skip = skip;
            this.orientation = orientation;
            this.idx = from;
            if (Dir.UPDATE_ORDER[idx] == skip) idx++;
        }

        public void forEachUpdatedPos(java.util.function.Consumer<Pos> out) {
            for (int d : Dir.UPDATE_ORDER) if (d != skip) out.accept(sourcePos.relative(d));
        }

        public boolean runNext(BlockLevel level) {
            int d = Dir.UPDATE_ORDER[idx++];
            Pos p = sourcePos.relative(d);
            int state = level.getBlockState(p);
            Orientation o = null;
            if (FeatureFlags.redstoneExperiments()) {
                if (orientation == null) orientation = ExperimentalRedstoneUtils.initialOrientation(level, skip < 0 ? -1 : Dir.opposite(skip), -1);
                o = orientation.withFront(d);
            }
            executeUpdate(level, state, p, sourceBlock, o, false, sourcePos);
            if (idx < 6 && Dir.UPDATE_ORDER[idx] == skip) idx++;
            return idx < 6;
        }
    }

    private final BlockLevel level;
    private final int maxChained;
    private final ArrayDeque<Entry> stack = new ArrayDeque<>();
    private final ArrayList<Entry> addedThisLayer = new ArrayList<>();
    private int count;

    public NeighborUpdater(BlockLevel level, int maxChainedNeighborUpdates) {
        this.level = level;
        this.maxChained = maxChainedNeighborUpdates;
    }

    public void shapeUpdate(int dir, int neighborState, Pos pos, Pos neighborPos, int flags, int recursionLeft) {
        if (!begin()) {
            addAndRun(pos, new ShapeUpdate(dir, neighborState, pos, neighborPos, flags, recursionLeft));
            return;
        }
        try {
            if (watchedByDebug()) debugUpdated(pos);
            executeShapeUpdate(level, dir, neighborState, pos, neighborPos, flags, recursionLeft);
            drain();
        } finally {
            end();
        }
    }

    public void neighborChanged(Pos pos, int block, Orientation orientation) {
        if (!begin()) {
            addAndRun(pos, new SimpleNeighborUpdate(pos, block, orientation));
            return;
        }
        try {
            if (watchedByDebug()) debugUpdated(pos);
            executeUpdate(level, level.getBlockState(pos), pos, block, orientation, false, pos);
            drain();
        } finally {
            end();
        }
    }

    public void neighborChanged(int state, Pos pos, int block, Orientation orientation, boolean moved) {
        if (!begin()) {
            addAndRun(pos, new FullNeighborUpdate(state, pos, block, orientation, moved));
            return;
        }
        try {
            if (watchedByDebug()) debugUpdated(pos);
            executeUpdate(level, state, pos, block, orientation, moved, pos);
            drain();
        } finally {
            end();
        }
    }

    /** skipDir < 0 이면 건너뛰는 방향 없음. */
    public void updateNeighborsAtExceptFromFacing(Pos pos, int block, int skipDir, Orientation orientation) {
        if (!begin()) {
            addAndRun(pos, new MultiNeighborUpdate(pos, block, skipDir, orientation, 0));
            return;
        }
        try {
            // 레드스톤 실험 기능이면 처음 요청 때 방향을 뽑는다(난수 한 번 — 이웃이 모두 반응 없어도 바닐라처럼 쓴다)
            boolean experiments = FeatureFlags.redstoneExperiments();
            if (experiments && orientation == null) orientation = ExperimentalRedstoneUtils.initialOrientation(level, skipDir < 0 ? -1 : Dir.opposite(skipDir), -1);
            boolean watched = level.gameEvents().wantsBlockPhysics();
            if (watchedByDebug()) {
                watched = true;
                for (int d : Dir.UPDATE_ORDER) if (d != skipDir) debugUpdated(pos.relative(d));
            }
            for (int i = 0; i < 6; i++) {
                int d = Dir.UPDATE_ORDER[i];
                if (d == skipDir) continue;
                int s = level.getBlockState(pos.x() + Dir.DX[d], pos.y() + Dir.DY[d], pos.z() + Dir.DZ[d]);
                if (!watched && inert(s, BlockBehaviors.NEIGHBOR_INERT)) continue;
                executeUpdate(level, s, pos.relative(d), block, experiments ? orientation.withFront(d) : null, false, pos);
                if (!addedThisLayer.isEmpty()) {   // 새 요청이 먼저다 — 남은 방향은 스택 맨 아래에 두고 이어 간다
                    if (hasNext(i + 1, skipDir)) stack.push(new MultiNeighborUpdate(pos, block, skipDir, orientation, i + 1));
                    drain();
                    return;
                }
            }
        } finally {
            end();
        }
    }

    private static boolean hasNext(int idx, int skip) { return idx < 5 || idx == 5 && Dir.UPDATE_ORDER[5] != skip; }

    /**
     * 지금 pos 둘레 여섯 칸에 이웃 갱신·모양 갱신을 보내도 아무 일도 없는가: 여섯 칸 모두 두 반응이 없는 블록이고, 지켜보는 플러그인(BlockPhysicsEvent·
     * 사용자 블록·블록 걸개)도 없다. 연쇄 도중이면 거짓 — 요청 수를 세어야 한다. 돌·흙 덩어리를 한꺼번에 바꿀 때 칸마다 요청 열둘을 만들지 않는다.
     */
    boolean nothingAround(Pos pos) {
        if (count > 0 || maxChained == 0 || level.gameEvents().wantsBlockPhysics() || watchedByDebug()) return false;
        for (int d = 0; d < 6; d++) {
            int s = level.getBlockState(pos.x() + Dir.DX[d], pos.y() + Dir.DY[d], pos.z() + Dir.DZ[d]);
            if (!inert(s, BlockBehaviors.SHAPE_INERT | BlockBehaviors.NEIGHBOR_INERT)) return false;
        }
        return true;
    }

    /** 그 칸 둘레 여섯 칸에 모양 갱신을 보내도 아무 일도 없는가({@link #nothingAround} 의 모양 갱신 판). */
    boolean quietShapesAround(int x, int y, int z) {
        if (count > 0 || maxChained == 0 || level.gameEvents().wantsBlockPhysics() || watchedByDebug()) return false;
        for (int d = 0; d < 6; d++) {
            if (!inert(level.getBlockState(x + Dir.DX[d], y + Dir.DY[d], z + Dir.DZ[d]), BlockBehaviors.SHAPE_INERT)) return false;
        }
        return true;
    }

    /** B.updateNeighbourShapes 와 같다 — 모양 갱신에 반응 없는 이웃은 좌표 객체도 요청도 만들지 않고 지난다. */
    void updateNeighbourShapes(int state, Pos pos, int flags, int recursionLeft) {
        boolean plain = count == 0 && maxChained != 0 && !level.gameEvents().wantsBlockPhysics() && !watchedByDebug();
        for (int d : Dir.SHAPE_ORDER) {
            if (plain && inert(level.getBlockState(pos.x() + Dir.DX[d], pos.y() + Dir.DY[d], pos.z() + Dir.DZ[d]), BlockBehaviors.SHAPE_INERT)) continue;
            shapeUpdate(Dir.opposite(d), state, pos.relative(d), pos, flags, recursionLeft);
        }
    }

    /** 그 상태의 칸이 kinds 갱신을 모두 흘려버리는가(사용자 블록의 바탕이거나 블록 걸개가 있으면 아니다). */
    private static boolean inert(int state, int kinds) {
        if ((BlockBehaviors.inert(state) & kinds) != kinds) return false;
        var custom = CustomBlockHooks.get();
        return (custom == null || !custom.carrier(state)) && VanillaBlockHooks.of(state) == null;
    }

    /** 연쇄의 처음 요청이면 요청 하나로 세고 참(바로 실행한다). 도는 중이거나 하나도 허락하지 않는 설정이면 거짓. */
    private boolean begin() {
        if (count > 0 || maxChained == 0) return false;
        count = 1;
        return true;
    }

    private void end() {
        if (!stack.isEmpty()) stack.clear();
        if (!addedThisLayer.isEmpty()) addedThisLayer.clear();
        count = 0;
    }

    private void addAndRun(Pos pos, Entry e) {
        boolean nested = count > 0;
        boolean limitReached = maxChained >= 0 && count >= maxChained;
        count++;
        if (!limitReached) {
            if (nested) addedThisLayer.add(e);
            else stack.push(e);
        } else if (count - 1 == maxChained) {
            log.error("Too many chained neighbor updates. Skipping the rest. First skipped position: {}", pos.toShortString());
        }
        if (!nested) runUpdates();
    }

    private void runUpdates() {
        try {
            drain();
        } finally {
            end();
        }
    }

    private void drain() {
        while (!stack.isEmpty() || !addedThisLayer.isEmpty()) {
            for (int i = addedThisLayer.size() - 1; i >= 0; i--) stack.push(addedThisLayer.get(i));
            addedThisLayer.clear();
            Entry top = stack.peek();
            if (watchedByDebug()) top.forEachUpdatedPos(this::debugUpdated);
            while (addedThisLayer.isEmpty()) {
                if (!top.runNext(level)) {
                    stack.pop();
                    break;
                }
            }
        }
    }

    private boolean watchedByDebug() { return level.debugWants(org.domi.furnace.server.debug.DebugKind.NEIGHBOR_UPDATES); }

    private void debugUpdated(Pos p) {
        level.debugEvent(p, org.domi.furnace.server.debug.DebugKind.NEIGHBOR_UPDATES, new org.domi.furnace.server.debug.DebugValues.Neighbor(p));
    }

    // ------------------------------------------------------------------ 바닐라 NeighborUpdater 정적

    /** executeShapeUpdate: 그 칸의 updateShape 결과로 updateOrDestroy. */
    public static void executeShapeUpdate(BlockLevel level, int dir, int neighborState, Pos pos, Pos neighborPos, int flags, int recursionLeft) {
        int state = level.getBlockState(pos);
        if ((flags & SKIP_SHAPE_UPDATE_ON_WIRE) != 0 && B.is(state, REDSTONE_WIRE)) return;
        var events = level.gameEvents();
        if (events.wantsBlockPhysics() && !events.blockPhysics(level.dimension(), pos, state, neighborPos, B.block(neighborState))) return;   // 플러그인 BlockPhysicsEvent 취소
        int newState = BlockBehaviors.at(level, pos, state).updateShape(state, dir, neighborState, level, pos, neighborPos);
        B.updateOrDestroy(state, newState, level, pos, flags, recursionLeft);
    }

    /** executeUpdate: neighborChanged 호출. sourcePos 는 플러그인에게 알리는 원천 칸 — Paper 처럼 한 칸만 알린 갱신이면 pos 자신이다. */
    public static void executeUpdate(BlockLevel level, int state, Pos pos, int sourceBlock, Orientation orientation, boolean moved, Pos sourcePos) {
        var events = level.gameEvents();
        if (events.wantsBlockPhysics() && !events.blockPhysics(level.dimension(), pos, state, sourcePos, sourceBlock)) return;   // 플러그인 BlockPhysicsEvent 취소
        BlockBehavior b = BlockBehaviors.at(level, pos, state);
        var hook = VanillaBlockHooks.of(b, state);
        if (hook == null || !hook.neighborChanged(level, pos, state, sourcePos)) b.neighborChangedFrom(state, level, pos, sourceBlock, orientation, moved, sourcePos);
    }
}
