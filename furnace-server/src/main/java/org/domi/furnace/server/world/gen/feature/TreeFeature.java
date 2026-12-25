package org.domi.furnace.server.world.gen.feature;

import org.domi.furnace.server.world.StateIds;
import org.domi.furnace.api.GameVersion;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.domi.furnace.server.world.block.BlockShapes;
import org.domi.furnace.server.world.block.ShapeUpdater;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.gen.carver.RandomTrace;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;
import org.domi.furnace.server.world.gen.feature.decorator.TreeDecorator;
import org.domi.furnace.server.world.gen.feature.trunk.TrunkPlacer;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.feature.TreeFeature")
public final class TreeFeature implements ConfiguredFeature {
    public static final Direction[] HORIZONTAL_DIRECTIONS = {
        Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST
    };

    private static final Direction[] ALL_DIRECTIONS = Direction.values();
    private static final int AIR = 0;
    private static final int WATER_MIN_STATE = StateIds.WATER_FIRST;
    private static final int WATER_MAX_STATE = StateIds.WATER_LAST;

    private final TreeConfig config;

    public TreeFeature(TreeConfig config) {
        this.config = config;
    }

    @Override
    public boolean place(FeatureWorldView view, WorldgenRandom random, int x, int y, int z) {
        BlockPos origin = new BlockPos(x, y, z);
        int treeHeight = config.trunkPlacer().getTreeHeight(random);
        int foliageHeight = config.foliagePlacer().foliageHeight(random, treeHeight, config);
        int trunkHeight = treeHeight - foliageHeight;
        int foliageRadius = config.foliagePlacer().foliageRadius(random, trunkHeight);
        // vanilla doPlace: rootPlacer가 있으면 trunkOrigin = rootPlacer.getTrunkOrigin(pos, random)
        // (trunk_offset_y 샘플로 RNG 소비) — 몸통이 origin보다 위에서 시작하고 그 사이를 뿌리가 채운다.
        BlockPos trunkOrigin = config.rootPlacer() != null
            ? config.rootPlacer().getTrunkOrigin(origin, random)
            : origin;
        if (RandomTrace.isActive()) RandomTrace.log("tree_begin x=" + x + " y=" + y + " z=" + z
            + " treeHeight=" + treeHeight
            + " foliageHeight=" + foliageHeight
            + " trunkHeight=" + trunkHeight
            + " foliageRadius=" + foliageRadius + " col=" + view.getBlock(x, y - 1, z) + "," + view.getBlock(x, y, z) + "," + view.getBlock(x, y + 1, z) + "," + view.getBlock(x, y + 2, z));
        int minY = Math.min(origin.y(), trunkOrigin.y());
        int maxY = Math.max(origin.y(), trunkOrigin.y()) + treeHeight + 1;
        if (minY < view.minY() + 1 || maxY > (view.maxY() + 1)) {
            if (RandomTrace.isActive()) RandomTrace.log("tree_fail height_bounds minY=" + minY + " maxY=" + maxY);
            return false;
        }

        int freeHeight = getMaxFreeTreeHeight(view, treeHeight, trunkOrigin);
        int minClippedHeight = config.minimumSize().minClippedHeight();
        if (freeHeight < treeHeight && (minClippedHeight < 0 || freeHeight < minClippedHeight)) {
            if (RandomTrace.isActive()) RandomTrace.log("tree_fail free_height freeHeight=" + freeHeight + " treeHeight=" + treeHeight
                + " minClippedHeight=" + minClippedHeight);
            return false;
        }

        List<BlockPos> roots = new ArrayList<>();
        List<BlockPos> logs = new ArrayList<>();
        List<BlockPos> leaves = new ArrayList<>();
        List<BlockPos> deco = new ArrayList<>();

        if (config.rootPlacer() != null
                && !config.rootPlacer().placeRoots(view, random, origin, trunkOrigin, config, roots)) {
            if (RandomTrace.isActive()) RandomTrace.log("tree_fail root_placement");
            return false;
        }

        List<TrunkPlacer.FoliageAttachment> attachments =
            config.trunkPlacer().placeTrunk(view, random, freeHeight, trunkOrigin, config, logs);
        for (TrunkPlacer.FoliageAttachment attachment : attachments) {
            config.foliagePlacer().createFoliage(view, random, config, freeHeight, attachment, foliageHeight, foliageRadius, leaves);
        }

        if (logs.isEmpty() && leaves.isEmpty()) {
            if (RandomTrace.isActive()) RandomTrace.log("tree_fail empty_output");
            return false;
        }

        if (!config.decorators().isEmpty()) {
            // vanilla TreeDecorator.Context — HashSet(중복 붕괴 + 삽입 순서에 따른 해시 순회 순서) 복사본을
            // Y만으로 stable sort한 리스트. Furnace BlockPos.hashCode가 vanilla Vec3i.hashCode와 동일하고
            // 삽입 순서(배치 순서)도 동일하므로 HashSet 순회 순서가 vanilla와 일치한다. 이전의 (y,x,z) 전체
            // 정렬은 같은 y 안의 순서가 vanilla와 달라 RNG 소비형 decorator(leave_vine·alter_ground·
            // attached_to_leaves 등)의 대상-draw 매핑이 어긋났다(mega-tree-placers task에서 수정).
            TreeDecorator.Context ctx = new TreeDecorator.Context(
                view, random, vanillaContextOrder(roots), vanillaContextOrder(logs), vanillaContextOrder(leaves), deco, config);
            for (TreeDecorator decorator : config.decorators()) decorator.place(ctx);
        }

        if (RandomTrace.isActive()) {
            int treeOrdinal = RandomTrace.currentTreeOrdinal();
            for (BlockPos pos : logs) {
                System.out.printf("FURNACE_TREE_LOG tree=%d x=%d y=%d z=%d%n",
                    treeOrdinal, pos.x(), pos.y(), pos.z());
            }
            for (BlockPos pos : leaves) {
                System.out.printf("FURNACE_TREE_LEAF tree=%d x=%d y=%d z=%d%n",
                    treeOrdinal, pos.x(), pos.y(), pos.z());
            }
        }

        updateLeaves(view, roots, logs, deco, leaves);
        if (RandomTrace.isActive()) RandomTrace.log("tree_success logs=" + logs.size() + " leaves=" + leaves.size() + " deco=" + deco.size());
        return true;
    }

    // vanilla Sets.newHashSet() 증분 삽입(용량 16에서 시작해 요소별 add)을 재현한 뒤 Y만으로 stable sort.
    // new HashSet<>(collection) 생성자는 초기 테이블 크기가 달라져 순회 순서가 어긋나므로 쓰지 않는다.
    private static List<BlockPos> vanillaContextOrder(List<BlockPos> placed) {
        HashSet<BlockPos> set = new HashSet<>();
        for (BlockPos pos : placed) set.add(pos);
        List<BlockPos> list = new ArrayList<>(set);
        list.sort(Comparator.comparingInt(BlockPos::y));
        return list;
    }

    private int getMaxFreeTreeHeight(FeatureWorldView view, int trunkHeight, BlockPos origin) {
        for (int y = 0; y <= trunkHeight + 1; y++) {
            int size = config.minimumSize().getSizeAtHeight(trunkHeight, y);
            for (int dx = -size; dx <= size; dx++) {
                for (int dz = -size; dz <= size; dz++) {
                    BlockPos pos = new BlockPos(origin.x() + dx, origin.y() + y, origin.z() + dz);
                    if (!config.trunkPlacer().isFree(view, pos, config) || (!config.ignoreVines() && isVine(view.getBlock(pos.x(), pos.y(), pos.z())))) {
                        return y - 2;
                    }
                }
            }
        }
        return trunkHeight;
    }

    // vanilla updateLeaves 대응 — BFS 소스는 logs, 사전 방문 처리(fill)는 decorations ∪ roots
    // (vanilla place()의 updateLeaves(level, box, set1=logs, set3=deco, set=roots) 인자 매핑).
    private void updateLeaves(FeatureWorldView view, List<BlockPos> rootPositions, List<BlockPos> trunkPositions,
                              List<BlockPos> decorationPositions, List<BlockPos> foliagePositions) {
        Bounds bounds = Bounds.enclosing(rootPositions, trunkPositions, decorationPositions, foliagePositions);
        if (bounds == null) return;

        if (RandomTrace.isActive()) {
            System.out.printf(
                "FURNACE_BFS_BOX minX=%d maxX=%d minY=%d maxY=%d minZ=%d maxZ=%d%n",
                bounds.minX(), bounds.maxX(), bounds.minY(), bounds.maxY(), bounds.minZ(), bounds.maxZ());
            for (BlockPos pos : trunkPositions) {
                System.out.printf("FURNACE_BFS_SOURCE %d %d %d%n", pos.x(), pos.y(), pos.z());
            }
        }

        List<Set<BlockPos>> buckets = new ArrayList<>(7);
        VisitMask mask = new VisitMask(bounds);
        for (int i = 0; i < 7; i++) buckets.add(new HashSet<>());
        buckets.get(0).addAll(trunkPositions);
        for (BlockPos pos : decorationPositions) {
            if (bounds.contains(pos)) mask.fill(pos);
        }
        for (BlockPos pos : rootPositions) {
            if (bounds.contains(pos)) mask.fill(pos);
        }

        boolean[] logs = logStates();
        int distance = 0;
        while (distance < 7) {
            if (buckets.get(distance).isEmpty()) {
                distance++;
                continue;
            }

            BlockPos pos = buckets.get(distance).iterator().next();
            buckets.get(distance).remove(pos);
            if (!bounds.contains(pos)) continue;

            if (distance != 0) {
                int current = view.getBlock(pos.x(), pos.y(), pos.z());
                if (isLeaves(current)) {
                    view.setBlock(pos.x(), pos.y(), pos.z(), withLeafDistance(current, distance));
                }
            }
            mask.fill(pos);

            for (Direction dir : ALL_DIRECTIONS) {
                BlockPos next = new BlockPos(pos.x() + dir.dx(), pos.y() + dir.dy(), pos.z() + dir.dz());
                if (!bounds.contains(next) || mask.isFilled(next)) continue;
                int nextState = view.getBlock(next.x(), next.y(), next.z());
                // vanilla LeavesBlock.getOptionalDistanceAt: 통나무(#logs)는 거리 0, DISTANCE 속성이 있는 잎은 그 값, 나머지는 건너뜀.
                // 이 나무 것이 아닌 통나무(이웃 나무)도 거리 0 원천으로 합류한다.
                int base;
                if (nextState >= 0 && nextState < logs.length && logs[nextState]) base = 0;
                else if (isLeaves(nextState)) base = anyLeafDistance(nextState);
                else continue;

                int nextDistance = Math.min(base, distance + 1);
                if (nextDistance >= 7) continue;
                buckets.get(nextDistance).add(next);
                distance = Math.min(distance, nextDistance);
            }
        }

        updateShapeAtEdge(view, bounds, mask);
    }

    // vanilla StructureTemplate.updateShapeAtEdge(level, 3, shape, ...) — DiscreteVoxelShape.forAllFaces 순서(Z축 선 →
    // Y축 선 → X축 선, 선의 첫 칸은 음의 방향 면·마지막 칸은 양의 방향 면)로 shape 가장자리 면마다 양쪽 블록의
    // updateShape를 호출한다: 지지를 잃은 덩굴·발광 이끼, 반쪽이 잎에 덮인 두 칸 꽃, 흙이 된 자리 옆 식물이 여기서 사라진다.
    private void updateShapeAtEdge(FeatureWorldView view, Bounds b, VisitMask mask) {
        int sx = b.maxX() - b.minX() + 1;
        int sy = b.maxY() - b.minY() + 1;
        int sz = b.maxZ() - b.minZ() + 1;
        // pass 0: l=x, m=y, n=z (NORTH/SOUTH) / pass 1: l=z, m=x, n=y (DOWN/UP) / pass 2: l=y, m=z, n=x (WEST/EAST)
        for (int pass = 0; pass < 3; pass++) {
            int sl = pass == 0 ? sx : pass == 1 ? sz : sy;
            int sm = pass == 0 ? sy : pass == 1 ? sx : sz;
            int sn = pass == 0 ? sz : pass == 1 ? sy : sx;
            Direction neg = pass == 0 ? Direction.NORTH : pass == 1 ? Direction.DOWN : Direction.WEST;
            Direction pos = pass == 0 ? Direction.SOUTH : pass == 1 ? Direction.UP : Direction.EAST;
            for (int l = 0; l < sl; l++) {
                for (int m = 0; m < sm; m++) {
                    boolean last = false;
                    for (int n = 0; n <= sn; n++) {
                        boolean present = n != sn && maskAt(mask, b, pass, l, m, n);
                        if (!last && present) edgeFace(view, b, pass, l, m, n, neg);
                        if (last && !present) edgeFace(view, b, pass, l, m, n - 1, pos);
                        last = present;
                    }
                }
            }
        }
    }

    private static int[] cell(int pass, int l, int m, int n) {
        return switch (pass) {
            case 0 -> new int[]{l, m, n};
            case 1 -> new int[]{m, n, l};
            default -> new int[]{n, l, m};
        };
    }

    private static boolean maskAt(VisitMask mask, Bounds b, int pass, int l, int m, int n) {
        int[] c = cell(pass, l, m, n);
        return mask.isFilled(new BlockPos(b.minX() + c[0], b.minY() + c[1], b.minZ() + c[2]));
    }

    private static void edgeFace(FeatureWorldView view, Bounds b, int pass, int l, int m, int n, Direction dir) {
        int[] c = cell(pass, l, m, n);
        int x = b.minX() + c[0];
        int y = b.minY() + c[1];
        int z = b.minZ() + c[2];
        if (view.edgeUpdater() != null) {   // 통로 모드(T-211): 바닐라처럼 나무 feature 안에서 바로, 실제 블록 동작으로
            view.edgeUpdater().update(x, y, z, dir.dx(), dir.dy(), dir.dz());
            return;
        }
        if (view.recordsLiveEdges()) {
            view.recordLiveEdge(x, y, z, dir.dx(), dir.dy(), dir.dz());
            return;
        }
        ShapeUpdater.updateEdge(view, BlockShapes.shared(), x, y, z, dir.ordinal());
    }

    // Reads DISTANCE property from any leaf block state ID.
    // 잎 열 종류는 블록마다 LEAVES_STATES_PER_BLOCK 칸씩 이어 있고(oak 부터 flowering_azalea 까지), 그 안에서 distance 는 LEAVES_DISTANCE_STEP 칸 보폭이다.
    // Distance = (offset / LEAVES_DISTANCE_STEP) + 1. 값은 state-ids.spec 이 블록 정의 표에서 푼다(StateIds).
    private static int anyLeafDistance(int stateId) {
        if (stateId < StateIds.LEAVES_FIRST || stateId > StateIds.LEAVES_LAST) return 7;
        return (stateId - StateIds.LEAVES_FIRST) % StateIds.LEAVES_STATES_PER_BLOCK / StateIds.LEAVES_DISTANCE_STEP + 1;
    }

    private static int withLeafDistance(int stateId, int distance) {
        return stateId - ((stateId - StateIds.LEAVES_FIRST) % StateIds.LEAVES_STATES_PER_BLOCK / StateIds.LEAVES_DISTANCE_STEP) * StateIds.LEAVES_DISTANCE_STEP + (distance - 1) * StateIds.LEAVES_DISTANCE_STEP;
    }

    private record Bounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        private static Bounds enclosing(List<BlockPos>... groups) {
            boolean found = false;
            int minX = 0;
            int minY = 0;
            int minZ = 0;
            int maxX = 0;
            int maxY = 0;
            int maxZ = 0;
            for (List<BlockPos> group : groups) {
                for (BlockPos pos : group) {
                    if (!found) {
                        minX = maxX = pos.x();
                        minY = maxY = pos.y();
                        minZ = maxZ = pos.z();
                        found = true;
                        continue;
                    }
                    minX = Math.min(minX, pos.x());
                    minY = Math.min(minY, pos.y());
                    minZ = Math.min(minZ, pos.z());
                    maxX = Math.max(maxX, pos.x());
                    maxY = Math.max(maxY, pos.y());
                    maxZ = Math.max(maxZ, pos.z());
                }
            }
            return found ? new Bounds(minX, minY, minZ, maxX, maxY, maxZ) : null;
        }

        private boolean contains(BlockPos pos) {
            return pos.x() >= minX && pos.x() <= maxX
                && pos.y() >= minY && pos.y() <= maxY
                && pos.z() >= minZ && pos.z() <= maxZ;
        }
    }

    private static final class VisitMask {
        private final Bounds bounds;
        private final boolean[] filled;
        private final int xSpan;
        private final int zSpan;

        private VisitMask(Bounds bounds) {
            this.bounds = bounds;
            this.xSpan = bounds.maxX() - bounds.minX() + 1;
            int ySpan = bounds.maxY() - bounds.minY() + 1;
            this.zSpan = bounds.maxZ() - bounds.minZ() + 1;
            this.filled = new boolean[xSpan * ySpan * zSpan];
        }

        private void fill(BlockPos pos) {
            filled[index(pos)] = true;
        }

        private boolean isFilled(BlockPos pos) {
            return filled[index(pos)];
        }

        private int index(BlockPos pos) {
            int x = pos.x() - bounds.minX();
            int y = pos.y() - bounds.minY();
            int z = pos.z() - bounds.minZ();
            return (y * zSpan + z) * xSpan + x;
        }
    }

    // vanilla Direction.Plane.HORIZONTAL faces 순서 (NORTH, EAST, SOUTH, WEST) — 1.21.1 trunk placer 전종이
    // Plane.HORIZONTAL.getRandomDirection을 쓴다. HORIZONTAL_DIRECTIONS(2D-data 순서 SOUTH,WEST,NORTH,EAST)와
    // 다름에 주의 — 이전에는 getRandomDirection이 HORIZONTAL_DIRECTIONS를 인덱싱해 방향 매핑이 vanilla와
    // 달랐다(acacia/dark oak가 assert되는 fixture가 없어 미검출이던 잠재 버그, mega-tree-placers task에서 수정).
    private static final Direction[] PLANE_HORIZONTAL = {
        Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST
    };

    public static Direction getRandomDirection(WorldgenRandom random) {
        return PLANE_HORIZONTAL[random.nextInt(4)];
    }

    // vanilla TreeFeature.validTreePos == isAir || is(#minecraft:replaceable_by_trees).
    // 태그 구성원(data/minecraft/tags/block/replaceable_by_trees.json, 1.21.1 —
    // worldgen-oracle/OracleMain 바인딩과 동일 목록): leaves(전종)·water·short_grass·fern·
    // dead_bush·seagrass·tall_seagrass·vine·glow_lichen·sunflower/lilac/rose_bush/peony/
    // tall_grass/large_fern·pitcher_plant·warped_roots·nether_sprouts·crimson_roots·hanging_roots.
    // leaves는 의도적으로 제외 — isLeaves(state)를 추가하면 (51532,5,7) 169→364, (1234,-49,-20)
    // 541→692로 fixture mismatch가 오히려 증가함을 A/B 측정으로 확인(round 5, round7에서 round6의
    // 9-grid spill 순서 수정 이후 재측정해도 동일 회귀 재현 — round5 가설이었던 "그 순서 버그"는
    // 9-grid spill 순서가 아닌 다른 원인이므로 아직 미해결. result7.md 참조). 그 근본 원인을
    // 먼저 잡기 전까지는 leaves 포함을 보류한다.
    public static boolean validTreePos(FeatureWorldView view, BlockPos pos, TreeConfig config) {
        int state = view.getBlock(pos.x(), pos.y(), pos.z());
        return isAir(state)
            || isWater(state)
            || isLeaves(state)
            || isReplaceableByTreesPlant(state);
    }

    private static boolean isReplaceableByTreesPlant(int stateId) {
        return stateId == StateIds.SHORT_GRASS
            || stateId == StateIds.FERN
            || stateId == StateIds.DEAD_BUSH
            || stateId == StateIds.SEAGRASS
            || (stateId >= StateIds.TALL_SEAGRASS_FIRST && stateId <= StateIds.TALL_SEAGRASS_LAST)
            || (stateId >= StateIds.VINE_FIRST && stateId <= StateIds.VINE_LAST)
            || (stateId >= StateIds.GLOW_LICHEN_FIRST && stateId <= StateIds.GLOW_LICHEN_LAST)
            || (stateId >= StateIds.TALL_FLOWERS_FIRST && stateId <= StateIds.TALL_FLOWERS_LAST) // sunflower·lilac·rose_bush·peony·tall_grass·large_fern
            || (stateId >= StateIds.PITCHER_PLANT_FIRST && stateId <= StateIds.PITCHER_PLANT_LAST)
            || stateId == StateIds.WARPED_ROOTS
            || stateId == StateIds.NETHER_SPROUTS
            || stateId == StateIds.CRIMSON_ROOTS
            || (stateId >= StateIds.HANGING_ROOTS_FIRST && stateId <= StateIds.HANGING_ROOTS_LAST);
    }

    public static boolean isWater(int stateId) {
        return stateId >= WATER_MIN_STATE && stateId <= WATER_MAX_STATE;
    }

    private record LogTable(List<String> blocks, boolean[] states) {}

    private static volatile LogTable logTable;

    /** #logs 소속 state 표. 데이터 팩 리로드로 태그가 바뀌면 다시 만든다(바닐라는 태그를 그때그때 읽는다). */
    public static boolean isLog(int state) { return logStates()[state]; }

    private static boolean[] logStates() {
        List<String> blocks = BlockTags.get().blocksOf("minecraft:logs");
        LogTable t = logTable;
        if (t == null || t.blocks() != blocks) {
            org.domi.furnace.server.world.BlockRegistry r = org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
            boolean[] states = new boolean[r.totalStateCount()];
            for (String b : blocks) {
                for (int s : r.stateIdsForBlock(b)) states[s] = true;
            }
            logTable = t = new LogTable(blocks, states);
        }
        return t.states();
    }

    private static volatile boolean[] persistentLeafTable;

    /** persistent=true 인 잎(플레이어가 놓은 잎) — 1.21.3 FoliagePlacer.tryPlaceLeaf 는 덮어쓰지 않는다. */
    private static boolean isPersistentLeaf(int stateId) {
        boolean[] t = persistentLeafTable;
        if (t == null) {
            org.domi.furnace.server.world.BlockRegistry r = org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
            t = new boolean[r.totalStateCount()];
            for (int s = StateIds.LEAVES_FIRST; s <= StateIds.LEAVES_LAST; s++) t[s] = BlockStates.hasValue(r, s, "persistent", "true");
            persistentLeafTable = t;
        }
        return stateId >= 0 && stateId < t.length && t[stateId];
    }

    /** FoliagePlacer.tryPlaceLeaf 의 조건: 영구 잎이 아니고 validTreePos. */
    public static boolean canPlaceLeaf(FeatureWorldView view, BlockPos pos, TreeConfig config) {
        return !isPersistentLeaf(view.getBlock(pos.x(), pos.y(), pos.z())) && validTreePos(view, pos, config);
    }

    public static boolean isLeaves(int stateId) {
        return stateId >= StateIds.LEAVES_FIRST && stateId <= StateIds.LEAVES_LAST;
    }

    public static boolean isDirt(int stateId, TreeConfig config) {
        return config.dirtStates().contains(stateId) && !config.dirtReplaceExemptStates().contains(stateId);
    }

    public static boolean isLog(int stateId, TreeConfig config) {
        return stateId >= StateIds.LOG_FIRST && stateId <= StateIds.LOG_LAST && (stateId < StateIds.CHERRY_LOG_FIRST || stateId > StateIds.CHERRY_LOG_LAST);
    }

    // 예전에는 손으로 쓴 숫자 범위가 vine 이 아닌 hanging_sign 상태 범위였던 적이 있다(숫자 직접 쓰기 때문에 생긴 버그) —
    // 이제 StateIds.VINE_FIRST/LAST 가 블록 정의 표에서 풀린다.
    private static boolean isVine(int stateId) {
        return stateId >= StateIds.VINE_FIRST && stateId <= StateIds.VINE_LAST;
    }

    public static boolean isAir(int stateId) {
        return stateId == AIR || stateId == StateIds.VOID_AIR || stateId == StateIds.CAVE_AIR;
    }

    // vanilla net.minecraft.core.Direction.values() 순서(DOWN,UP,NORTH,SOUTH,WEST,EAST)와 일치시킨다 —
    // TreeFeature.updateLeaves의 BFS가 이 순서로 이웃을 순회·enqueue하므로, values() 순서가 다르면
    // 동일 좌표가 이중 버킷에 들어가는 경합(양쪽 엔진 모두 구조적으로 존재) 발생 시 최종 distance 값이 갈린다.
    public enum Direction {
        DOWN(0, -1, 0, -1, "down"),
        UP(0, 1, 0, -1, "up"),
        NORTH(0, 0, -1, 2, "north"),
        SOUTH(0, 0, 1, 0, "south"),
        WEST(-1, 0, 0, 1, "west"),
        EAST(1, 0, 0, 3, "east");

        private final int dx;
        private final int dy;
        private final int dz;
        private final int horizontalIndex;
        private final String name;

        Direction(int dx, int dy, int dz, int horizontalIndex, String name) {
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
            this.horizontalIndex = horizontalIndex;
            this.name = name;
        }

        public int dx() { return dx; }
        public int dy() { return dy; }
        public int dz() { return dz; }
        public int horizontalIndex() { return horizontalIndex; }
        public String propertyName() { return name; }

        public Direction opposite() {
            return switch (this) {
                case SOUTH -> NORTH;
                case WEST -> EAST;
                case NORTH -> SOUTH;
                case EAST -> WEST;
                case DOWN -> UP;
                case UP -> DOWN;
            };
        }
    }
}
