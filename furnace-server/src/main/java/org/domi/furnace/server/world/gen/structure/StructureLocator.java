// 가장 가까운 구조물 찾기 — 바닐라 ChunkGenerator.findNearestMapStructure(/locate structure, 탐험 지도).
package org.domi.furnace.server.world.gen.structure;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.server.world.ChunkPos;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.chunk.ChunkGenerator")
public final class StructureLocator {

    /** 찾은 위치(StructurePlacement.getLocatePos: 시작 청크 모서리 + locate_offset)와 구조물 id. */
    public record Found(int x, int y, int z, String structureId) {}

    private final StructureEngine engine;
    private final TerrainAccess terrain;

    public StructureLocator(StructureEngine engine, TerrainAccess terrain) {
        this.engine = engine;
        this.terrain = terrain;
    }

    /** findNearestMapStructure(..., skipKnownStructures=false) — /locate, 엔더의 눈, 돌고래. */
    public Found findNearest(List<String> structures, int ox, int oy, int oz, int searchRadius) {
        return findNearest(structures, ox, oy, oz, searchRadius, false);
    }

    /**
     * findNearestMapStructure(level, structures, pos, searchRadius, skipKnownStructures).
     * skipKnown(제도사 거래, 전리품 exploration_map 의 skip_existing_chunks)이면 후보마다 바닐라 tryAddReference 를 한다:
     * references 가 1 이상인 시작점은 건너뛰고, 아니면 1 올리고 고른다. 바닐라처럼 동심원 배치는 더 가까운 후보를 찾을 때마다,
     * 무작위 분산 배치는 배치마다 처음 찾은 것에 올린다(가장 가까운 것이 아니어도).
     * 구조물들을 배치별로 묶어, 동심원 배치는 링 위치 전부를, 무작위 분산 배치는 반경 0..searchRadius 의 격자 테두리를
     * 안쪽부터 훑어 처음 찾은 테두리에서 가장 가까운 것을 돌려준다. 없으면 null.
     */
    public Found findNearest(List<String> structures, int ox, int oy, int oz, int searchRadius, boolean skipKnown) {
        Map<StructureRegistry.SetDef, Set<String>> byPlacement = new LinkedHashMap<>();
        for (String id : structures) {
            for (StructureRegistry.SetDef set : engine.placementsFor(id)) byPlacement.computeIfAbsent(set, k -> new LinkedHashSet<>()).add(id);
        }
        if (byPlacement.isEmpty()) return null;
        Found best = null;
        double bestDist = Double.MAX_VALUE;
        List<Map.Entry<StructureRegistry.SetDef, Set<String>>> spread = new ArrayList<>();
        for (var e : byPlacement.entrySet()) {
            StructureRegistry.SetDef set = e.getKey();
            if (set.rings() != null) {
                Found f = nearestInRings(e.getValue(), set, ox, oy, oz, skipKnown);
                if (f != null) {
                    double d = distSqr(ox, oy, oz, f);
                    if (d < bestDist) { bestDist = d; best = f; }
                }
            } else if (set.spread() != null) {
                spread.add(e);
            }
        }
        if (!spread.isEmpty()) {
            int cx = ox >> 4, cz = oz >> 4;
            for (int r = 0; r <= searchRadius; r++) {
                boolean found = false;
                for (var e : spread) {
                    Found f = nearestInSpreadRing(e.getValue(), e.getKey(), cx, cz, r, skipKnown);
                    if (f != null) {
                        found = true;
                        double d = distSqr(ox, oy, oz, f);
                        if (d < bestDist) { bestDist = d; best = f; }
                    }
                }
                if (found) return best;
            }
        }
        return best;
    }

    private Found nearestInRings(Set<String> ids, StructureRegistry.SetDef set, int ox, int oy, int oz, boolean skipKnown) {
        Found best = null;
        double bestDist = Double.MAX_VALUE;
        if (skipKnown) {   // 더 가까운 후보를 찾을 때마다 가리킨 수를 올리므로 바닐라 순서 그대로 다 본다
            for (long key : engine.ringPositions(set)) {
                double d = ringDistSqr(key, ox, oy, oz);
                if (best == null || d < bestDist) {
                    Found f = structureAt(ids, set, (int) (key >> 32), (int) key, true);
                    if (f != null) { best = f; bestDist = d; }
                }
            }
            return best;
        }
        // 답은 구조물이 있는 자리 중 가장 가까운 것(같으면 앞 번호)이다. 옮기기 전 자리로 잰 최소 거리가 가까운 것부터 보면
        // 지금 답보다 가까울 수 없는 자리는 옮긴 위치(바이옴 3천여 칸 읽기)를 구하지 않아도 된다.
        StructureEngine.Rings rings = engine.rings(set);
        int count = rings.count();
        double[] least = new double[count];
        Integer[] order = new Integer[count];
        for (int n = 0; n < count; n++) {
            double dx = least(rings.rx[n], ox), dz = least(rings.rz[n], oz), dy = 32 - oy;
            least[n] = dx * dx + dy * dy + dz * dz;
            order[n] = n;
        }
        java.util.Arrays.sort(order, java.util.Comparator.comparingDouble(n -> least[n]));
        int bestN = -1;
        for (int n : order) {
            if (best != null && least[n] > bestDist) break;
            long key = rings.at(n);
            double d = ringDistSqr(key, ox, oy, oz);
            if (best == null || d < bestDist || d == bestDist && n < bestN) {
                Found f = structureAt(ids, set, (int) (key >> 32), (int) key, false);
                if (f != null) { best = f; bestDist = d; bestN = n; }
            }
        }
        return best;
    }

    /** 링 위치는 청크 가운데·y 32 로 거리를 잰다. */
    private static double ringDistSqr(long key, int ox, int oy, int oz) {
        double dx = ((int) (key >> 32) << 4) + 8 - ox, dy = 32 - oy, dz = ((int) key << 4) + 8 - oz;
        return dx * dx + dy * dy + dz * dz;
    }

    /** 옮기기 전 청크 좌표 r 의 자리가 옮긴 뒤 o(블록)에서 한 축으로 떨어질 수 있는 가장 짧은 거리. */
    private static double least(int r, int o) {
        return Math.max(0, Math.abs((double) (r << 4) + 8 - o) - (StructureEngine.RING_SHIFT << 4));
    }

    private Found nearestInSpreadRing(Set<String> ids, StructureRegistry.SetDef set, int cx, int cz, int r, boolean skipKnown) {
        RandomSpreadStructurePlacement p = set.spread();
        int spacing = p.spacing();
        for (int dx = -r; dx <= r; dx++) {
            boolean edgeX = dx == -r || dx == r;
            for (int dz = -r; dz <= r; dz++) {
                boolean edgeZ = dz == -r || dz == r;
                if (!edgeX && !edgeZ) continue;
                ChunkPos c = p.getPotentialStructureChunk(engine.seed(), cx + spacing * dx, cz + spacing * dz);
                Found f = structureAt(ids, set, c.x(), c.z(), skipKnown);
                if (f != null) return f;
            }
        }
        return null;
    }

    /**
     * getStructureGeneratingAt: 그 청크에 후보 구조물 중 하나의 시작점이 생기면 위치.
     * skipKnown 이면 바닐라 StructureCheck(references != 0 이면 START_NOT_PRESENT) + tryAddReference.
     */
    private Found structureAt(Set<String> ids, StructureRegistry.SetDef set, int cx, int cz, boolean skipKnown) {
        String id = engine.startOf(set, cx, cz, terrain);
        if (id == null || !ids.contains(id)) return null;
        if (skipKnown && !engine.references().tryAddReference(id, cx, cz)) return null;
        int[] off = engine.registry().locateOffset(set.id());
        return new Found((cx << 4) + off[0], off[1], (cz << 4) + off[2], id);
    }

    /** {@link #presence} 의 답: 없음 · 이미 만들어진 시작점이 있음 · 만들면 생길 자리. */
    public enum Presence { ABSENT, PRESENT, EXPECTED }

    /** 바닐라 StructureCheck.checkStart: 저장됐거나 불러온 시작점이면 references 로, 모르면 생성기로 답한다. */
    public Presence presence(String id, int cx, int cz, boolean skipKnown) {
        int references = engine.references().get(id, cx, cz);
        if (engine.references().knownOrMinus(id, cx, cz) >= 0) return skipKnown && references > 0 ? Presence.ABSENT : Presence.PRESENT;
        for (StructureRegistry.SetDef set : engine.placementsFor(id)) {
            if (engine.isStructureChunk(set, cx, cz) && id.equals(engine.startOf(set, cx, cz, terrain))) return Presence.EXPECTED;
        }
        return Presence.ABSENT;
    }

    /** 바닐라 StructureCheck.incrementReference. 이미 가리킨 시작점이면 false. */
    public boolean addReference(String id, int cx, int cz) { return engine.references().tryAddReference(id, cx, cz); }

    private static double distSqr(int ox, int oy, int oz, Found f) {
        double dx = f.x() - ox, dy = f.y() - oy, dz = f.z() - oz;
        return dx * dx + dy * dy + dz * dz;
    }
}
