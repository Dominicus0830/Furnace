// 바닐라 StructureUtils: 시험 칸 비우기와 시험 블록 찾기.
package org.domi.furnace.server.gametest;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.TestInstanceBlockEntity;
import org.domi.furnace.server.command.EntityOps;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.world.RegionLevel;
import org.domi.furnace.server.world.World;
import org.domi.furnace.server.world.poi.PoiManager;
import org.domi.furnace.server.world.poi.PoiTypes;

@VanillaPort("net.minecraft.gametest.framework.StructureUtils")
public final class TestArea {

    private TestArea() {}

    /** clearSpaceForStructure: 상자 둘레(옆 2~3, 아래 3, 위 20)를 비운다. 구조물 바닥 한 칸 아래보다 낮은 곳은 돌. */
    public static void clearSpace(RegionLevel level, int[] box) {
        int stoneBelow = box[1] - 1;
        int x0 = box[0] - 2, y0 = box[1] - 3, z0 = box[2] - 3, x1 = box[3] + 3, y1 = box[4] + 20, z1 = box[5] + 3;
        int stone = B.defaultState(B.id("stone")), air = B.defaultState(B.id("air"));
        for (int z = z0; z <= z1; z++) {
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    Pos p = new Pos(x, y, z);
                    int state = y < stoneBelow ? stone : air;
                    level.setBlock(p, state, 818);
                    level.updateNeighborsAt(p, B.block(state));
                }
            }
        }
        level.blockTicks().clearArea(x0, y0, z0, x1, y1, z1);
        level.clearBlockEvents(x0, y0, z0, x1, y1, z1);
        for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(x0, y0, z0, x1 + 1, y1 + 1, z1 + 1), en -> true)) e.discard();
    }

    static CompletableFuture<Void> clearSpace(World world, int[] box) {
        int minCx = (box[0] - 2) >> 4, minCz = (box[2] - 3) >> 4, maxCx = (box[3] + 3) >> 4, maxCz = (box[5] + 3) >> 4;
        return world.whenAreaTogether(minCx, minCz, maxCx, maxCz)
                .thenCompose(v -> EntityOps.atRegion(world, box[0], box[2], region -> {
                    clearSpace((RegionLevel) region.level(), box);
                    return null;
                }));
    }

    /** findTestBlocks: 반경 안의 시험 인스턴스 블록(이 region 의 POI). */
    public static List<Pos> findTestBlocks(RegionLevel level, Pos center, int radius) {
        return level.poiManager().findAll(t -> t == PoiTypes.TEST_INSTANCE, p -> true, center, radius, PoiManager.Occupancy.ANY);
    }

    public static Pos findNearest(RegionLevel level, Pos center, int radius) {
        return findTestBlocks(level, center, radius).stream().min(Comparator.comparingInt(p -> manhattan(p, center))).orElse(null);
    }

    private static int manhattan(Pos a, Pos b) { return Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y()) + Math.abs(a.z() - b.z()); }

    private static boolean contains(RegionLevel level, Pos testBlock, Pos pos) {
        if (!(level.getBlockEntity(testBlock) instanceof TestInstanceBlockEntity be)) return false;
        int[] b = be.structureBox();
        return pos.x() >= b[0] && pos.x() <= b[3] && pos.y() >= b[1] && pos.y() <= b[4] && pos.z() >= b[2] && pos.z() <= b[5];
    }

    public static Pos findContaining(RegionLevel level, Pos pos, int radius) {
        return findTestBlocks(level, pos, radius).stream().filter(p -> contains(level, p, pos)).findFirst().orElse(null);
    }

    /** lookedAtTestPos: 눈에서 200칸 시선에 걸리는 시험 칸 가운데 from 에 가장 가까운 것. */
    public static List<Pos> lookedAt(RegionLevel level, Pos from, double eyeX, double eyeY, double eyeZ, double dirX, double dirY, double dirZ) {
        return findTestBlocks(level, from, 200).stream()
                .filter(p -> level.getBlockEntity(p) instanceof TestInstanceBlockEntity be
                        && clips(be.structureBounds(), eyeX, eyeY, eyeZ, dirX * 200, dirY * 200, dirZ * 200))
                .sorted(Comparator.comparingDouble(p -> distSqr(p, from))).limit(1).toList();
    }

    private static double distSqr(Pos a, Pos b) {
        double dx = a.x() - b.x(), dy = a.y() - b.y(), dz = a.z() - b.z();
        return dx * dx + dy * dy + dz * dz;
    }

    /** 선분 (o, o+d) 가 상자에 들어가는가(시작점이 안쪽이면 바닐라 AABB.clip 처럼 거짓). */
    private static boolean clips(AABB box, double ox, double oy, double oz, double dx, double dy, double dz) {
        if (ox > box.minX() && ox < box.maxX() && oy > box.minY() && oy < box.maxY() && oz > box.minZ() && oz < box.maxZ()) return false;
        double[] o = {ox, oy, oz}, d = {dx, dy, dz}, min = {box.minX(), box.minY(), box.minZ()}, max = {box.maxX(), box.maxY(), box.maxZ()};
        double lo = 0, hi = 1;
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1.0e-7) {
                if (o[i] < min[i] || o[i] > max[i]) return false;
                continue;
            }
            double a = (min[i] - o[i]) / d[i], b = (max[i] - o[i]) / d[i];
            lo = Math.max(lo, Math.min(a, b));
            hi = Math.min(hi, Math.max(a, b));
        }
        return lo <= hi;
    }
}
