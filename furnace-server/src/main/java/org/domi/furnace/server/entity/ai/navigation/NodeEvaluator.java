// 바닐라 NodeEvaluator: 길찾기가 노드와 이웃을 만들고 칸의 종류를 판정하는 기반. 문 통과/열기, 물 위 뜨기, 울타리 넘기 같은 설정을 가진다.
package org.domi.furnace.server.entity.ai.navigation;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Mob;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.pathfinder.NodeEvaluator")
public abstract class NodeEvaluator {
    protected ChunkLevel level;
    protected Mob mob;
    private PathScratch scratch;
    private PathfindingContext context;
    private boolean batch;
    protected int entityWidth, entityHeight, entityDepth;
    protected boolean canPassDoors = true;
    protected boolean canOpenDoors, canFloat, canWalkOverFences;

    public void prepare(ChunkLevel level, Mob mob) {
        this.level = level;
        this.mob = mob;
        scratch().clearNodes();
        context = null;
        entityWidth = (int) Math.floor(mob.bbWidth() + 1.0F);
        entityHeight = (int) Math.floor(mob.bbHeight() + 1.0F);
        entityDepth = (int) Math.floor(mob.bbWidth() + 1.0F);
    }

    public void done() {
        level = null;
        mob = null;
        context = null;
        if (!batch) releaseScratch();
    }

    /**
     * 여러 길을 잇달아 찾는 동안 칸 종류·바닥 높이·충돌 기억을 이어 쓴다(멀리 뛰기가 한 틱에 후보마다 길을 찾는다). 그 사이 블록·몹의 자리와 비용표·
     * 문 설정이 바뀌지 않을 때만 쓸 것. 반드시 {@link #endBatch} 로 끝낸다.
     */
    public void beginBatch() {
        releaseScratch();
        batch = true;
    }

    public void endBatch() {
        batch = false;
        releaseScratch();
    }

    private void releaseScratch() {
        if (scratch != null) scratch.release();
        scratch = null;
    }

    protected final PathScratch scratch() {
        if (scratch == null) scratch = PathScratch.take();
        return scratch;
    }

    /** 이번 탐색의 문맥(몹은 탐색하는 동안 움직이지 않는다). */
    protected final PathfindingContext context() {
        if (context == null) context = new PathfindingContext(level, mob);
        return context;
    }

    /** 이 몹이 그 칸에 섰을 때의 종류 — 탐색 동안 칸마다 한 번만 계산한다. */
    protected PathType getCachedPathType(int x, int y, int z) {
        long key = new Pos(x, y, z).asLong();
        PathType t = scratch().type(scratch.cell(key));
        if (t == null) {
            t = hooked(x, y, z, getPathTypeOfMob(context(), x, y, z, mob));
            scratch().type(scratch.cell(key), t);
        }
        return t;
    }

    protected Node getNode(Pos p) { return getNode(p.x(), p.y(), p.z()); }

    protected Node getNode(int x, int y, int z) { return scratch().node(x, y, z); }

    public abstract Node getStart();

    public abstract Target getTarget(double x, double y, double z);

    protected Target getTargetNodeAt(double x, double y, double z) {
        return new Target(getNode((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)));
    }

    public abstract int getNeighbors(Node[] out, Node node);

    public abstract PathType getPathTypeOfMob(PathfindingContext ctx, int x, int y, int z, Mob mob);

    /** 노드 칸 종류에 몹의 플러그인 훅을 씌운다(훅이 없으면 그대로). 칸별 기억에 넣기 전에 한 번. */
    protected final PathType hooked(int x, int y, int z, PathType vanilla) {
        PathTypeHook h = mob.pathTypeHook();
        if (h == null) return vanilla;
        PathType t = h.apply(x, y, z, vanilla);
        return t == null ? vanilla : t;
    }

    public abstract PathType getPathType(PathfindingContext ctx, int x, int y, int z);

    public PathType getPathType(Mob mob, Pos pos) {
        return getPathType(new PathfindingContext(mob.level(), mob), pos.x(), pos.y(), pos.z());
    }

    public void setCanPassDoors(boolean v) { canPassDoors = v; }

    public void setCanOpenDoors(boolean v) { canOpenDoors = v; }

    public void setCanFloat(boolean v) { canFloat = v; }

    public void setCanWalkOverFences(boolean v) { canWalkOverFences = v; }

    public boolean canPassDoors() { return canPassDoors; }

    public boolean canOpenDoors() { return canOpenDoors; }

    public boolean canFloat() { return canFloat; }

    public boolean canWalkOverFences() { return canWalkOverFences; }
}
