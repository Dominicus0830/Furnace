package org.domi.furnace.server.world.gen.feature;

import org.domi.furnace.server.world.gen.noise.NoiseRandom;
import org.domi.furnace.server.world.gen.noise.PositionalRandom;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.gen.carver.RandomTrace;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;
import org.domi.furnace.server.world.gen.carver.XoroshiroWorldgenRandom;
import org.domi.furnace.server.world.gen.noise.XoroshiroRandomSource;
import org.domi.furnace.server.world.gen.structure.BoundingBox;
import org.domi.furnace.server.world.gen.structure.StructureRegistry;
import org.domi.furnace.server.world.gen.structure.StructureStart;

public final class FeaturePlacer {



    private final long seed;
    private final BiomeFeatureData biomeData;
    private final FeatureSorter sorter;
    private final BlockRegistry blocks;
    /** 바닐라 RandomState.getOrCreateRandomFactory("minecraft:worldgen_region_random") 미러 — WorldGenLevel.getRandom()의 원천. */
    private final PositionalRandom regionRandomFactory;

    private volatile org.domi.furnace.server.world.gen.structure.StructureEngine structureEngine;

    public void setStructureEngine(org.domi.furnace.server.world.gen.structure.StructureEngine e) { this.structureEngine = e; }

    /** 그 월드의 레벨 서비스(구조물 몹 finalizeSpawn 의 난이도·시간 — WorldGenRegion 이 서버 레벨에서 읽는 값, T-221). */
    private volatile java.util.function.Supplier<org.domi.furnace.server.block.LevelServices> levelServices =
            () -> org.domi.furnace.server.block.LevelServices.DEFAULT;

    public void setLevelServices(java.util.function.Supplier<org.domi.furnace.server.block.LevelServices> s) { this.levelServices = s; }

    public FeaturePlacer(long seed, BiomeFeatureData biomeData, FeatureSorter sorter, BlockRegistry blocks) {
        this(seed, biomeData, sorter, blocks, new XoroshiroRandomSource(seed).forkPositional());
    }

    /** @param randomState RandomState.random — WorldGenRegion.getRandom 은 그 위의 "worldgen_region_random" 팩토리(legacy 차원은 LCG). */
    public FeaturePlacer(long seed, BiomeFeatureData biomeData, FeatureSorter sorter, BlockRegistry blocks, PositionalRandom randomState) {
        this.seed = seed;
        this.biomeData = biomeData;
        this.sorter = sorter;
        this.blocks = blocks;
        this.regionRandomFactory = randomState.fromHashOf("minecraft:worldgen_region_random").forkPositional();
    }

    /** WorldGenRegion.getRandom: 가운데 청크 원점에서 시작하는 새 난수. */
    public NoiseRandom regionRandom(int cx, int cz) { return regionRandomFactory.at(cx * 16, 0, cz * 16); }

    // 진단용 플래그 — 디버깅 완료 후 제거
    private static final boolean DEBUG = Boolean.getBoolean("furnace.featureDebug");
    private static final boolean BLOCK_DEBUG = Boolean.getBoolean("furnace.featureBlockDebug");

    public void decorate(FeatureWorldView view, Set<String> biomeSet, int cx, int cz) {
        decorate(view, biomeSet, cx, cz, List.of());
    }

    /**
     * starts: 이 청크(cx,cz)가 자신의 ProtoColumn에서 직접 생성한 StructureStart 목록(현재 desert_pyramid만).
     * vanilla ChunkGenerator.applyBiomeDecoration — 구조물 postProcess는 해당 step(F1: SURFACE_STRUCTURES)의
     * feature들보다 먼저, 같은 featureRandom 시퀀스(F3)로 실행된다. writableArea는 이 청크(F2, 16x16)만.
     */
    /** furnace.yml seeds.features(Paper feature-seeds): configured feature 이름 → 그 지형지물에만 쓰는 씨앗. */
    private volatile java.util.Map<String, Long> featureSeeds = java.util.Map.of();

    public void featureSeeds(String text) {
        java.util.Map<String, Long> out = new java.util.HashMap<>();
        for (String part : text.split(",")) {
            if (part.isBlank()) continue;
            int eq = part.lastIndexOf('=');
            try {
                String name = part.substring(0, Math.max(eq, 0)).strip();
                if (name.isEmpty()) throw new NumberFormatException();
                long own = Long.parseLong(part.substring(eq + 1).strip());
                if (own != -1L) out.put(name.indexOf(':') < 0 ? "minecraft:" + name : name, own);   // -1 은 Paper 처럼 정하지 않은 것
            } catch (NumberFormatException bad) {
                org.slf4j.LoggerFactory.getLogger(FeaturePlacer.class).warn(org.domi.furnace.server.i18n.Lang.t("worldgen.feature-seed-invalid", part.strip()));
            }
        }
        featureSeeds = java.util.Map.copyOf(out);
    }

    /** 지금 쓰는 지형지물 씨앗(configured feature 이름 → 씨앗). */
    public java.util.Map<String, Long> featureSeeds() { return featureSeeds; }

    /** 다른 생성기의 지형지물 씨앗을 그대로 쓴다(같은 월드의 사본). */
    public void featureSeedsOf(FeaturePlacer from) { featureSeeds = from.featureSeeds; }

    public void decorate(FeatureWorldView view, Set<String> biomeSet, int cx, int cz, List<StructureStart> starts) {
        decorate(view, biomeSet, cx, cz, starts, null);
    }

    /**
     * hooks(W3 월드젠 훅)가 있으면: DECORATION 바닐라를 끈 원점은 구조물 조각·지형지물 모두 건너뛴다(CraftBukkit 의
     * shouldGenerateDecorations=false — applyBiomeDecoration 이 addVanillaDecorations 를 부르지 않는다, T-217). 켠 원점에서 FEATURES 를 끄면
     * 지형지물만 건너뛰고(구조물 조각은 그대로), 켠 원점도 훅이 거절한 지형지물만 건너뛴다. 지형지물마다 난수 씨앗을 다시 정하므로
     * 하나를 빼도 다른 지형지물의 배치 난수는 그대로다(WorldGenRegion 공용 난수를 이어 쓰는 몇몇은 달라질 수 있다).
     */
    public void decorate(FeatureWorldView view, Set<String> biomeSet, int cx, int cz, List<StructureStart> starts,
                         org.domi.furnace.server.world.gen.GenHooks hooks) {
        // 바닐라 WorldGenRegion.getRandom() — 이 청크(cx,cz) 원점에 fork, 구조물+feature 전체가 순차 공유 소비.
        NoiseRandom regionRandom = regionRandom(cx, cz);
        // 구조물 몹·플러그인 영역 소환의 world(WorldGenRegion): 같은 레벨 난수·그 청크 참조 시작점·서버 레벨 값(T-221) — 장식을 끈 청크도(populator 소환)
        view.setMobEnv(org.domi.furnace.server.world.gen.structure.StructureMobs.generation(view, regionRandom, starts, levelServices.get(),
                structureEngine));
        view.setRegionRandom(regionRandom);
        if (hooks != null && !hooks.vanilla(org.domi.furnace.api.worldgen.GenerationStage.DECORATION, cx, cz)) return;
        boolean vanillaFeatures = hooks == null || hooks.vanilla(org.domi.furnace.api.worldgen.GenerationStage.FEATURES, cx, cz);
        WorldgenRandom random = new XoroshiroWorldgenRandom();
        long decorationSeed = random.setDecorationSeed(seed, cx * 16, cz * 16);
        WorldgenRandom featureRandom = new XoroshiroWorldgenRandom();

        if (DEBUG) {
            System.out.printf("FURNACE decorate cx=%d cz=%d decorationSeed=%d biomes=%s%n",
                cx, cz, decorationSeed, new java.util.TreeSet<>(biomeSet));
        }

        for (int step = 0; step < BiomeFeatureData.STEP_COUNT; step++) {
            if (!starts.isEmpty() && structureEngine != null) {
                // vanilla: step 그룹의 구조물마다 setFeatureSeed(decorationSeed, m, step), m = 그 step 안 레지스트리 순번(시작점이 없어도 증가).
                int m = 0;
                for (StructureRegistry.Def def : structureEngine.registry().structuresOfStep(step)) {
                    boolean seeded = false;
                    java.util.List<StructureStart> ofDef = new java.util.ArrayList<>();
                    for (StructureStart start : starts) if (start.structureId().equals(def.id())) ofDef.add(start);
                    // 바닐라: 청크 참조 집합(LongOpenHashSet) 순회 순서대로 — 난수를 이어 쓰므로 순서가 결과를 바꾼다.
                    for (StructureStart start : org.domi.furnace.server.world.gen.structure.ReferenceOrder.order(ofDef)) {
                        if (!seeded) {
                            featureRandom.setFeatureSeed(decorationSeed, m, step);
                            seeded = true;
                        }
                        synchronized (start) {
                            // 바닐라: 호출마다 새 쓰기 상자(getWritableArea: 월드의 맨 아래·맨 위 층은 뺀다) — 조각이 상자를 넓혀도(네더 화석) 다음 시작점에 새지 않는다
                            BoundingBox writableBox = new BoundingBox(
                                cx * 16, view.minBuildHeight() + 1, cz * 16, cx * 16 + 15, view.maxBuildHeight() - 1, cz * 16 + 15);
                            start.placeInChunk(structureEngine, view, featureRandom, regionRandom, writableBox, cx, cz,
                                    org.domi.furnace.api.event.world.StructureGenerateEvent.Cause.WORLD_GENERATION);
                        }
                    }
                    m++;
                }
            }
            if (!vanillaFeatures) continue;
            FeatureSorter.StepFeatureData stepData = sorter.featuresPerStep().get(step);
            TreeSet<Integer> indices = new TreeSet<>();
            for (String biome : biomeSet) {
                for (PlacedFeature feature : biomeData.featuresForStep(biome, step)) {
                    int idx = stepData.indexOf(feature);
                    if (idx < 0) {
                        throw new IllegalStateException("PlacedFeature not interned for biome " + biome + " step " + step);
                    }
                    indices.add(idx);
                }
            }
            if (DEBUG && !indices.isEmpty()) {
                System.out.printf("FURNACE step=%d indices=%s%n", step, indices);
            }
            for (int idx : indices) {
                PlacedFeature pf = stepData.features().get(idx);
                long base = decorationSeed;
                var custom = featureSeeds;
                if (!custom.isEmpty()) {
                    String configured = biomeData.configuredIdOf(pf);
                    Long own = configured == null ? null : custom.get(configured);
                    if (own != null) base = featureRandom.setDecorationSeed(own, cx * 16, cz * 16);
                }
                featureRandom.setFeatureSeed(base, idx, step);
                String featureId = biomeData.idOf(pf);
                // id 없는 인라인 지형지물(평지 fill_layer)은 훅에 묻지 않는다 — 바닐라에도 레지스트리 id 가 없다
                if (hooks != null && featureId != null && !hooks.feature(featureId, cx, cz)) continue;
                long featureSeed = base + idx + 10000L * step;
                int[] before = BLOCK_DEBUG ? snapshotGrid(view) : null;
                if (DEBUG) {
                    System.out.printf("FURNACE step=%d idx=%d featureSeed=%d id=%s%n",
                        step, idx, featureSeed, featureId);
                }
                boolean trace = RandomTrace.shouldTrace(cx, cz, step, idx, featureId);
                if (trace) RandomTrace.begin(seed, cx, cz, step, idx, featureId, featureSeed);
                boolean placed;
                try {
                    placed = pf.placeWithBiomeCheck(view, featureRandom, cx * 16, cz * 16,
                            biomeData.validBiomeIds(pf));
                } finally {
                    if (trace) RandomTrace.end();
                }
                if (BLOCK_DEBUG) {
                    int[] after = snapshotGrid(view);
                    int changed = countChanged(before, after);
                    if (placed || changed > 0) {
                        System.out.printf(
                            "  FURNACE step=%d idx=%d id=%s placed=%s changed=%d firstChange=%s%n",
                            step, idx, featureId, placed, changed, firstChange(before, after, cx, cz, view.minBuildHeight()));
                        logChangedBlocks(before, after, cx, cz, view.minBuildHeight(), step, idx, featureId);
                    }
                }
            }
        }
    }

    /** 현재 origin(view.cx/cz) 뿐 아니라 3x3 grid 전체(48x48)를 스냅샷 — cross-origin spill(이웃 청크로의
     * 나무 캐노피 유출) 탐지용. 좌표는 view.cx()*16-16 ~ +31 범위(중심 청크 기준 -1..+2 offset). */
    private static int[] snapshotGrid(FeatureWorldView view) {
        int minY = view.minBuildHeight(), maxY = view.maxBuildHeight();
        int[] snapshot = new int[(maxY - minY) * 48 * 48];
        int index = 0;
        int minX = view.cx() * 16 - 16;
        int minZ = view.cz() * 16 - 16;
        for (int y = minY; y < maxY; y++) {
            for (int lz = 0; lz < 48; lz++) {
                for (int lx = 0; lx < 48; lx++) {
                    snapshot[index++] = view.getBlock(minX + lx, y, minZ + lz);
                }
            }
        }
        return snapshot;
    }

    private static int countChanged(int[] before, int[] after) {
        int changed = 0;
        for (int i = 0; i < before.length; i++) {
            if (before[i] != after[i]) changed++;
        }
        return changed;
    }

    private static String firstChange(int[] before, int[] after, int cx, int cz, int minY) {
        for (int i = 0; i < before.length; i++) {
            if (before[i] == after[i]) continue;
            int plane = 48 * 48;
            int y = minY + i / plane;
            int rem = i % plane;
            int lz = rem / 48 - 16;
            int lx = rem % 48 - 16;
            return String.format("originCx=%d originCz=%d gridLx=%d y=%d gridLz=%d %d->%d",
                cx, cz, lx, y, lz, before[i], after[i]);
        }
        return "-";
    }

    private static void logChangedBlocks(int[] before, int[] after, int cx, int cz, int minY, int step, int idx, String id) {
        for (int i = 0; i < before.length; i++) {
            if (before[i] == after[i]) continue;
            int plane = 48 * 48;
            int y = minY + i / plane;
            int rem = i % plane;
            int lz = rem / 48 - 16;
            int lx = rem % 48 - 16;
            int wx = cx * 16 + lx;
            int wz = cz * 16 + lz;
            System.out.printf(
                "BLOCK_DELTA source=FURNACE originCx=%d originCz=%d step=%d idx=%d id=%s wx=%d y=%d wz=%d old=%d new=%d%n",
                cx, cz, step, idx, id, wx, y, wz, before[i], after[i]);
        }
    }

    public BiomeFeatureData biomeData() {
        return biomeData;
    }

    public FeatureSorter sorter() {
        return sorter;
    }
}
