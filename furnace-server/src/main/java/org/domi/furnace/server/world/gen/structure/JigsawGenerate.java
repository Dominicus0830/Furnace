// 바닐라 JigsawPlacement.generateJigsaw(level, pool, target, maxDepth, pos, keepJigsaws): 직소 블록의 "생성" 버튼과 /place jigsaw 가 쓴다.
// 바닐라는 조각이 닿는 청크를 그 자리에서 읽는다. 여기서는 조각을 먼저 짜고, 안 올라온 청크가 있으면 올린 뒤 한 region 것이 되면 놓는다.
package org.domi.furnace.server.world.gen.structure;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.server.world.LiveGrid;
import org.domi.furnace.server.world.RegionLevel;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement")
public final class JigsawGenerate {

    private JigsawGenerate() {}

    /** 짠 조각과 놓을 때 덮는 청크 범위(격자 정사각형, 양 끝 포함). */
    private record Plan(List<JigsawPiece> pieces, int x, int y, int z, int minCx, int minCz, int maxCx, int maxCz) {}

    /**
     * region 스레드에서 부른다. 조각 생성에 실패하면 false(풀 없음·붙을 곳 없음 등). 청크가 다 올라와 있으면 끝난 future 를 준다.
     * 범위가 격자 상한보다 크면 LiveGrid.GridException(tooLarge) 을 던진다.
     */
    public static CompletableFuture<Boolean> generate(RegionLevel level, NoiseWorldSource gen, String pool, String target, int maxDepth,
                                                      int x, int y, int z, boolean keepJigsaws) {
        Plan plan = plan(gen, pool, target, maxDepth, x, y, z);
        if (plan == null) return CompletableFuture.completedFuture(false);
        if (loaded(level, plan)) {
            place(level, gen, plan, keepJigsaws);
            return CompletableFuture.completedFuture(true);
        }
        return level.world().withLoadedArea(plan.minCx(), plan.minCz(), plan.maxCx(), plan.maxCz(), region -> {
            place(region.level(), gen, plan, keepJigsaws);
            return true;
        });
    }

    private static Plan plan(NoiseWorldSource gen, String pool, String target, int maxDepth, int x, int y, int z) {
        List<JigsawPiece> pieces = JigsawStructure.generateForCommand(gen.structureEngine(), gen, pool, target, maxDepth, x, y, z);
        if (pieces == null) return null;
        int minCx = x >> 4, minCz = z >> 4, maxCx = minCx, maxCz = minCz;
        for (JigsawPiece piece : pieces) {
            BoundingBox b = piece.boundingBox();
            minCx = Math.min(minCx, b.minX() >> 4); minCz = Math.min(minCz, b.minZ() >> 4);
            maxCx = Math.max(maxCx, b.maxX() >> 4); maxCz = Math.max(maxCz, b.maxZ() >> 4);
        }
        // LiveGrid.covering 과 같은 정사각형
        int cx = Math.floorDiv(minCx + maxCx, 2), cz = Math.floorDiv(minCz + maxCz, 2);
        int r = Math.max(Math.max(Math.max(cx - minCx, maxCx - cx), Math.max(cz - minCz, maxCz - cz)), 1);
        if (r > LiveGrid.MAX_GRID_RADIUS) throw new LiveGrid.GridException(true);
        return new Plan(pieces, x, y, z, cx - r, cz - r, cx + r, cz + r);
    }

    private static boolean loaded(RegionLevel level, Plan plan) {
        for (int cx = plan.minCx(); cx <= plan.maxCx(); cx++)
            for (int cz = plan.minCz(); cz <= plan.maxCz(); cz++)
                if (level.listenerChunk(cx, cz) == null) return false;
        return true;
    }

    private static void place(RegionLevel level, NoiseWorldSource gen, Plan plan, boolean keepJigsaws) {
        LiveGrid grid = LiveGrid.covering(level, plan.minCx(), plan.minCz(), plan.maxCx(), plan.maxCz(), gen.seed());
        WorldgenRandom random = new WorldgenRandom();
        random.setSeed(level.random().nextLong());
        grid.mobsWith(random);   // 템플릿 몹(finalizeEntities): world = 이 레벨
        BoundingBox infinite = new BoundingBox(Integer.MIN_VALUE / 2, Integer.MIN_VALUE / 2, Integer.MIN_VALUE / 2,
                Integer.MAX_VALUE / 2, Integer.MAX_VALUE / 2, Integer.MAX_VALUE / 2);
        PostCtx ctx = new PostCtx(gen.structureEngine(), grid.view, random, random, infinite, plan.x() >> 4, plan.z() >> 4, plan.x(), plan.y(), plan.z());
        for (JigsawPiece piece : plan.pieces()) piece.place(ctx, keepJigsaws);
        grid.checkComplete();
        grid.commit(2);   // 템플릿·구조물 배치 flag(2) — 모양 갱신은 사본 안에서 이미 했다
    }
}
