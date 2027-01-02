// 구조물 엔진 — structure_set 배치 판정, 가중치 선택, StructureStart 생성, 템플릿/프로세서/블록 상태 도구 보관.
package org.domi.furnace.server.world.gen.structure;

import org.domi.furnace.server.config.game.GameValues;
import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.config.game.GameKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.block.BlockShapes;
import org.domi.furnace.server.world.gen.WorldgenPacks;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;
import org.domi.furnace.server.world.gen.structure.template.BlockStateTable;
import org.domi.furnace.server.world.gen.structure.template.ProcessorLists;
import org.domi.furnace.server.world.gen.structure.template.StructureTemplate;
import org.domi.furnace.server.world.gen.structure.template.TemplateManager;

public final class StructureEngine {

    private final BlockRegistry blocks;
    private final BlockStateTable table;
    private final BlockShapes shapes;
    private final ProcessorLists processorLists;
    private final StructureRegistry registry;
    private final long seed;
    private final Set<String> possibleBiomes;
    private final WorldgenPacks packs;
    /** 읽어 둔 템플릿. epoch 이 TemplateManager 의 것과 다르면(/reload·구조물 블록 저장) 버리고 새로 읽는다. */
    private volatile Templates templates = new Templates(TemplateManager.epoch(), new ConcurrentHashMap<>());

    private record Templates(long epoch, Map<String, StructureTemplate> byId) {}

    private volatile TemplateManager templateManager;
    private final Set<String> warned = ConcurrentHashMap.newKeySet();
    private final Map<String, StructureType> types = new ConcurrentHashMap<>();
    private final Map<String, Function<StructureRegistry.Def, StructureType>> factories = new ConcurrentHashMap<>();

    public StructureEngine(BlockRegistry blocks, long seed, Set<String> possibleBiomes) {
        this.blocks = blocks;
        this.table = BlockStateTable.of(blocks);
        this.shapes = BlockShapes.of(blocks);
        this.packs = WorldgenPacks.current();
        this.processorLists = new ProcessorLists(blocks, packs);
        this.registry = new StructureRegistry(packs);
        this.seed = seed;
        this.possibleBiomes = possibleBiomes;
        StructureTypes.registerAll(this);
        // 팩의 조각 풀을 미리 읽어 잘못된 것을 시작 때 알린다(처음 쓰는 청크가 아니라)
        for (org.domi.furnace.server.data.ResourceId id : packs.items(WorldgenPacks.Kind.TEMPLATE_POOL).keySet()) pools.pool(id.toString());
    }

    /** 이 엔진이 읽는 데이터 팩 월드젠 자료(만들 때 고정). */
    public WorldgenPacks packs() { return packs; }

    /**
     * 구조물 모양을 읽을 월드의 템플릿 저장소(바닐라 StructureTemplateManager: 월드 generated → 데이터 팩 → 내장). 붙이지 않으면(시험·임시 월드)
     * 데이터 팩 → 내장만 본다.
     */
    public void templateManager(TemplateManager m) {
        templateManager = m;
        templates = new Templates(TemplateManager.epoch(), new ConcurrentHashMap<>());
    }

    public TemplateManager templateManager() { return templateManager; }

    public BlockRegistry blocks() { return blocks; }

    public BlockStateTable table() { return table; }

    public BlockShapes shapes() { return shapes; }

    public ProcessorLists processorLists() { return processorLists; }

    public StructureRegistry registry() { return registry; }

    public long seed() { return seed; }

    private final StructureReferences references = new StructureReferences();

    /** 이 차원 구조물 시작점들의 references(탐험 지도 skipKnownStructures). */
    public StructureReferences references() { return references; }

    // FeatureWorldView 가 돌려주는 biome 정수 id → 이름(레지스트리 순서). 구조물 조각의 biome 태그 검사(광산 mineshaft_blocking)에 쓴다.
    private volatile String[] biomeRegistryNames = new String[0];

    public void setBiomeRegistryNames(String[] names) { this.biomeRegistryNames = names; }

    public String biomeName(int id) {
        String[] n = biomeRegistryNames;
        return id >= 0 && id < n.length ? n[id] : "";
    }

    /** FluidState.is(FluidTags.WATER) — 물 블록, 물을 가진 식물, waterlogged 블록. */
    public boolean hasWaterFluid(int state) {
        String n = table.name(state);
        if (n.equals("minecraft:water") || n.equals("minecraft:bubble_column") || n.equals("minecraft:kelp") || n.equals("minecraft:kelp_plant")
            || n.equals("minecraft:seagrass") || n.equals("minecraft:tall_seagrass")) return true;
        return "true".equals(table.prop(state, "waterlogged"));
    }

    private final Map<String, Set<String>> tagSets = new ConcurrentHashMap<>();

    /** 블록 태그("minecraft:xxx") → 블록 이름 집합. */
    public Set<String> blockTagSet(String tag) {
        return tagSets.computeIfAbsent(tag, t -> new java.util.HashSet<>(org.domi.furnace.server.world.gen.feature.BlockTags.get().blocksOf(t)));
    }

    private final Map<String, Integer> stateCache = new ConcurrentHashMap<>();

    /** "minecraft:name[prop=value,...]" → 기본 상태에 지정한 속성만 바꾼 상태 id. */
    public int state(String spec) {
        return stateCache.computeIfAbsent(spec, sp -> {
            String name = sp;
            int br = sp.indexOf('[');
            Map<String, String> props = new java.util.LinkedHashMap<>();
            if (br >= 0) {
                name = sp.substring(0, br);
                String body = sp.substring(br + 1, sp.lastIndexOf(']'));
                if (!body.isBlank()) for (String kv : body.split(",")) {
                    int eq = kv.indexOf('=');
                    props.put(kv.substring(0, eq).strip(), kv.substring(eq + 1).strip());
                }
            }
            if (!name.contains(":")) name = "minecraft:" + name;
            int st = blocks.defaultStateId(name);
            for (Map.Entry<String, String> e : props.entrySet()) {
                if (!table.has(st, e.getKey())) throw new IllegalArgumentException("no such property: " + sp);
                st = table.with(st, e.getKey(), e.getValue());
            }
            return st;
        });
    }

    private final JigsawPools pools = new JigsawPools(this);
    private volatile java.util.function.Function<String, org.domi.furnace.server.world.gen.feature.PlacedFeature> placedFeatures = id -> null;

    public JigsawPools pools() { return pools; }

    public void setPlacedFeatureSource(java.util.function.Function<String, org.domi.furnace.server.world.gen.feature.PlacedFeature> f) { placedFeatures = f; }

    /** 조각 풀 feature 요소의 지형지물. 읽지 못하면(없는 이름·지원하지 않는 설정) 한 번 알리고 null. */
    public org.domi.furnace.server.world.gen.feature.PlacedFeature placedFeature(String id) {
        try {
            return placedFeatures.apply(id);
        } catch (RuntimeException e) {
            packs.warnOnce("feature " + id, () -> Lang.t("worldgen-packs.feature-failed", id, e));
            return null;
        }
    }

    /**
     * 구조물 모양. 없으면 빈 템플릿이다(바닐라 getOrCreate). 저장소의 템플릿은 구조물 블록 저장이 제자리에서 고치므로 그때의 모습을 떠서 쓴다 —
     * 같은 epoch 안에서는 늘 같은 객체를 준다.
     */
    public StructureTemplate template(String id) {
        TemplateManager m = templateManager;
        if (m != null) m.settle(id);
        Templates t = templates;
        long now = TemplateManager.epoch();
        if (t.epoch() != now) templates = t = new Templates(now, new ConcurrentHashMap<>());
        StructureTemplate have = t.byId().get(id);
        return have != null ? have : t.byId().computeIfAbsent(id, this::loadTemplate);
    }

    private StructureTemplate loadTemplate(String id) {
        org.domi.furnace.server.data.ResourceId rid = org.domi.furnace.server.data.ResourceId.tryParse(id);
        if (rid == null) return StructureTemplate.empty();
        TemplateManager m = templateManager;
        if (m != null) return m.get(rid).map(StructureTemplate::snapshot).orElseGet(StructureTemplate::empty);
        return TemplateManager.loadFromPacks(blocks, rid).orElseGet(() -> StructureTemplate.load(blocks, id));
    }

    public void registerType(String typeName, Function<StructureRegistry.Def, StructureType> factory) {
        factories.put(typeName, factory);
    }

    public StructureType typeOf(StructureRegistry.Def def) {
        return types.computeIfAbsent(def.id(), k -> {
            Function<StructureRegistry.Def, StructureType> f = factories.get(def.type());
            if (f == null) return null;
            return f.apply(def);
        });
    }

    // ------------------------------------------------------------------ 배치 판정

    /**
     * 이 생성기가 쓰는 구조물 세트 id(null = 레지스트리 전부). 평지(FlatLevelSource.createState)는 structure_overrides 만 쓴다 —
     * 빈 집합이면 구조물이 없다.
     */
    private volatile Set<String> allowedSets;

    public void setAllowedSets(Set<String> ids) { this.allowedSets = ids == null ? null : Set.copyOf(ids); }

    /** {@link #setAllowedSets} 로 정한 세트(null = 레지스트리 전부). */
    public Set<String> allowedSets() { return allowedSets; }

    /** 이 엔진의 월드(바이옴 소스)가 만들 수 있는 세트인가 — ChunkGeneratorStructureState.hasBiomesForStructureSet. */
    private boolean possibleSet(StructureRegistry.SetDef set) {
        Set<String> allowed = allowedSets;
        if (allowed != null && !allowed.contains(set.id())) return false;
        for (StructureRegistry.Entry e : set.entries()) {
            StructureRegistry.Def d = registry.structure(e.structureId());
            for (String b : d.biomes()) if (possibleBiomes.contains(b)) return true;
        }
        return false;
    }

    /** StructurePlacement.isStructureChunk(state, x, z) */
    public boolean isStructureChunk(StructureRegistry.SetDef set, int cx, int cz) {
        if (set.spread() != null) {
            if (!set.spread().isStructureChunk(seed, cx, cz)) return false;
        } else {
            if (!ringsContain(set, cx, cz) || !set.rings().allows(seed, cx, cz)) return false;
        }
        StructureRegistry.ExclusionZone ez = set.exclusion();
        if (ez != null) {
            StructureRegistry.SetDef other = registry.original(ez.otherSet());
            int r = ez.chunkCount();
            for (int i = cx - r; i <= cx + r; i++) {
                for (int j = cz - r; j <= cz + r; j++) {
                    if (isStructureChunk(other, i, j)) return false;
                }
            }
        }
        return true;
    }

    /** concentric_rings 배치(strongholds): ChunkGeneratorStructureState.getRingPositionsFor 결과에 들어 있는가. */
    private boolean ringsContain(StructureRegistry.SetDef set, int cx, int cz) {
        Rings ring = rings(set);
        // 바이옴 쪽으로 옮기는 거리는 RING_SHIFT 청크까지라, 그보다 먼 자리는 옮긴 위치를 구하지 않아도 이 청크가 아니다
        for (int n = 0; n < ring.count(); n++) {
            if (Math.abs(cx - ring.rx[n]) <= RING_SHIFT && Math.abs(cz - ring.rz[n]) <= RING_SHIFT && ring.at(n) == packRing(cx, cz)) return true;
        }
        return false;
    }

    /** findBiomeHorizontal(반경 112 블록)이 옮길 수 있는 가장 먼 거리(청크): 자리 가운데(+8)에서 ±112 블록 → −7..+7. */
    static final int RING_SHIFT = 7;

    static long packRing(int cx, int cz) { return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL); }

    private volatile TerrainAccess ringTerrain;
    private final Map<String, Rings> ringCache = new ConcurrentHashMap<>();

    /** 링 위치 계산에 쓸 바이옴 소스(월드 생성기). */
    public void setRingTerrain(TerrainAccess t) { this.ringTerrain = t; }

    /** ChunkGeneratorStructureState.concentricRingsSeed — createForNormal 은 월드 시드, createForFlat(FlatLevelSource)은 0. */
    private volatile long concentricRingsSeed;
    private volatile boolean concentricRingsSeedSet;

    public void setConcentricRingsSeed(long s) { this.concentricRingsSeed = s; this.concentricRingsSeedSet = true; ringCache.clear(); }

    /** ChunkGeneratorStructureState.generateRingPositions — 링 위치 전부. 아직 안 구한 자리를 다 구하므로 몇 초 걸릴 수 있다(자리 하나면 {@link #rings}). */
    public long[] ringPositions(StructureRegistry.SetDef set) {
        Rings r = rings(set);
        // 바이옴 탐색은 위치마다 독립(바닐라도 비동기 병렬) — 병렬로 계산
        return java.util.stream.IntStream.range(0, r.count()).parallel().mapToLong(r::at).toArray();
    }

    Rings rings(StructureRegistry.SetDef set) {
        return ringCache.computeIfAbsent(set.id(), k -> new Rings(set.rings(), ringTerrain,
                strongholdSeed >= 0 && k.equals("minecraft:strongholds") ? strongholdSeed : concentricRingsSeedSet ? concentricRingsSeed : seed));
    }

    /** furnace.yml seeds.* 이름과 그것이 바꾸는 구조물 세트. */
    private static final Object[][] SEEDED_SETS = {
            {GameKeys.SEED_VILLAGE, "villages"}, {GameKeys.SEED_DESERT, "desert_pyramids"}, {GameKeys.SEED_IGLOO, "igloos"},
            {GameKeys.SEED_JUNGLE, "jungle_temples"}, {GameKeys.SEED_SWAMP, "swamp_huts"}, {GameKeys.SEED_OUTPOST, "pillager_outposts"},
            {GameKeys.SEED_MONUMENT, "ocean_monuments"}, {GameKeys.SEED_MANSION, "woodland_mansions"}, {GameKeys.SEED_SHIPWRECK, "shipwrecks"},
            {GameKeys.SEED_OCEAN, "ocean_ruins"}, {GameKeys.SEED_PORTAL, "ruined_portals"}, {GameKeys.SEED_NETHER, "nether_complexes"},
            {GameKeys.SEED_FOSSIL, "nether_fossils"}, {GameKeys.SEED_ENDCITY, "end_cities"}, {GameKeys.SEED_ANCIENT_CITY, "ancient_cities"},
            {GameKeys.SEED_TRAIL_RUINS, "trail_ruins"}, {GameKeys.SEED_BURIED_TREASURE, "buried_treasures"}, {GameKeys.SEED_MINESHAFT, "mineshafts"}};

    private volatile long strongholdSeed = -1;
    private volatile GameValues seeds;

    /** 같은 월드의 새 생성기로 옮길 때: from 에 적용한 구조물 시드를 그대로 적용한다. */
    public void seedsOf(StructureEngine from) {
        GameValues v = from.seeds;
        if (v != null) seeds(v);
    }

    /** 월드를 열 때 furnace.yml 의 구조물 시드를 적용한다. -1(정하지 않음)이면 데이터 팩 값 그대로다. */
    public void seeds(GameValues values) {
        for (Object[] row : SEEDED_SETS) {
            int salt = values.i((GameKey) row[0]);
            if (salt >= 0) registry.salt("minecraft:" + row[1], salt);
        }
        seeds = values;
        int rings = values.i(GameKeys.SEED_STRONGHOLD);
        if (rings != strongholdSeed) {
            strongholdSeed = rings;
            ringCache.clear();
        }
    }

    /**
     * 동심원 배치의 자리들. 각도·거리(난수만)는 바로 정하고, 선호 바이옴 쪽으로 옮긴 위치는 물어본 자리만 그때 구한다 — 자리 하나가 바이옴 3천여 칸을
     * 읽어, 요새 128 곳을 첫 청크 생성 때 다 구하면 생성 스레드가 모두 몇 초 멈췄다. 자리마다 난수가 따로(fork)라 구하는 순서와 무관하게 값이 같다.
     */
    static final class Rings {
        /** 옮기기 전 청크 좌표. */
        final int[] rx, rz;
        private final long[] forks;
        private final Set<String> preferredBiomes;
        private final TerrainAccess terrain;
        /** 옮긴 위치(packRing). null 이면 아직 안 구했다 — 두 스레드가 같이 구해도 값이 같다. */
        private final java.util.concurrent.atomic.AtomicReferenceArray<Long> found;

        Rings(StructureRegistry.ConcentricRings p, TerrainAccess terrain, long ringsSeed) {
            int count = terrain == null ? 0 : p.count();
            this.terrain = terrain;
            this.preferredBiomes = p.preferredBiomes();
            this.rx = new int[count];
            this.rz = new int[count];
            this.forks = new long[count];
            this.found = new java.util.concurrent.atomic.AtomicReferenceArray<>(count);
            if (count == 0) return;
            int distance = p.distance(), spread = p.spread();
            var random = new org.domi.furnace.server.world.gen.carver.LegacyRandom(ringsSeed);
            double angle = random.nextDouble() * Math.PI * 2.0;
            int inRing = 0, ring = 0;
            for (int n = 0; n < count; n++) {
                double dist = (double) (4 * distance + distance * ring * 6) + (random.nextDouble() - 0.5) * (double) distance * 2.5;
                rx[n] = (int) Math.round(Math.cos(angle) * dist);
                rz[n] = (int) Math.round(Math.sin(angle) * dist);
                forks[n] = random.nextLong();   // randomsource.fork()
                angle += (Math.PI * 2.0) / (double) spread;
                inRing++;
                if (inRing == spread) {
                    ring++;
                    inRing = 0;
                    spread += 2 * spread / (ring + 1);
                    spread = Math.min(spread, count - n);
                    angle += random.nextDouble() * Math.PI * 2.0;
                }
            }
        }

        int count() { return rx.length; }

        /** n 번째 자리의 시작 청크(packRing). */
        long at(int n) {
            Long v = found.get(n);
            if (v == null) {
                int[] b = findBiomeHorizontal(terrain, rx[n] * 16 + 8, 0, rz[n] * 16 + 8, 112, preferredBiomes, new org.domi.furnace.server.world.gen.carver.LegacyRandom(forks[n]));
                v = b != null ? packRing(Math.floorDiv(b[0], 16), Math.floorDiv(b[1], 16)) : packRing(rx[n], rz[n]);
                found.set(n, v);
            }
            return v;
        }
    }

    /** BiomeSource.findBiomeHorizontal(x, y, z, radius, 1, predicate, random, findClosest=false) → {blockX, blockZ} 또는 null. */
    private static int[] findBiomeHorizontal(TerrainAccess t, int x, int y, int z, int radius, Set<String> biomes,
                                             org.domi.furnace.server.world.gen.carver.LegacyRandom random) {
        String fixed = t.fixedBiome();
        if (fixed != null) {
            // FixedBiomeSource.findBiomeHorizontal(findClosest=false): 맞으면 반경 안 무작위 블록(x 먼저, 그다음 z)
            if (!biomes.contains(fixed)) return null;
            int bx = x - radius + random.nextInt(radius * 2 + 1);
            int bz = z - radius + random.nextInt(radius * 2 + 1);
            return new int[]{bx, bz};
        }
        int qx = x >> 2, qz = z >> 2, qr = radius >> 2, qy = y >> 2;
        int[] result = null;
        int found = 0;
        for (int dz = -qr; dz <= qr; dz++) {
            for (int dx = -qr; dx <= qr; dx++) {
                int sx = qx + dx, sz = qz + dz;
                if (biomes.contains(t.biomeAt(sx << 2, qy << 2, sz << 2))) {
                    if (result == null || random.nextInt(found + 1) == 0) result = new int[]{sx << 2, sz << 2};
                    found++;
                }
            }
        }
        return result;
    }

    // ------------------------------------------------------------------ 시작점 생성

    // generate-structures=false 에 해당하는 스위치 — 구조물 없이 만든 순정 fixture 와 대조하는 테스트가 끈다.
    private volatile boolean structuresEnabled = true;

    public void setStructuresEnabled(boolean enabled) { this.structuresEnabled = enabled; }

    public boolean structuresEnabled() { return structuresEnabled; }

    /** 이 청크가 시작점인 모든 구조물의 StructureStart (ChunkGenerator.createStructures). */
    public List<StructureStart> createStarts(int cx, int cz, TerrainAccess terrain) {
        List<StructureStart> out = new ArrayList<>();
        if (!structuresEnabled) return out;
        for (StructureRegistry.SetDef set : registry.sets().values()) {
            if (!possibleSet(set)) continue;
            if (!isStructureChunk(set, cx, cz)) continue;
            startsForSet(set, cx, cz, terrain, out);
        }
        keepStored(cx, cz, out);
        return out;
    }

    /** 저장된 청크의 시작점 구조물 id 들(완성된 청크가 디스크에 없으면 null). */
    public interface StoredStarts {
        Set<String> at(int chunkX, int chunkZ);
    }

    private volatile StoredStarts storedStarts;

    public void setStoredStarts(StoredStarts s) { this.storedStarts = s; }

    /**
     * 이미 저장된 청크가 시작점이면 그때 실제로 있던 구조물만 남긴다. 시작점을 이웃 청크마다 다시 계산하는 서버라, 쓰던 월드에 팩을 넣으면 옛 땅에서 시작하는
     * 새 구조물이 새 땅 쪽만 잘려 생기기 때문이다(바닐라는 저장된 시작점을 읽으므로 옛 청크에 새 구조물이 시작되지 않는다). 팩이 없으면 계산과 저장이
     * 늘 같아 보지 않는다.
     */
    private void keepStored(int cx, int cz, List<StructureStart> out) {
        StoredStarts stored = storedStarts;
        if (stored == null || out.isEmpty() || !packs.active()) return;
        Set<String> ids = stored.at(cx, cz);
        if (ids != null) out.removeIf(s -> !ids.contains(s.structureId()));
    }

    /** 새 시작점을 받아들일지 정하는 곳(플러그인 이벤트 — Paper AsyncStructureSpawnEvent). */
    public interface StartGate {
        /** 물어볼 이가 있는가. 거짓이면 모두 받아들인다. */
        boolean active();

        boolean allow(StructureStart start);
    }

    /** 구조물을 청크에 놓기 직전에 변형기를 묻는 곳(플러그인 이벤트 — Paper AsyncStructureGenerateEvent). */
    public interface PlaceGate {
        boolean active();

        /** box 는 지금 쓸 수 있는 상자. 바꿀 것이 없으면 null. */
        org.domi.furnace.server.world.gen.structure.template.PlaceHook open(org.domi.furnace.server.world.gen.feature.FeatureWorldView view, StructureStart start,
                org.domi.furnace.api.event.world.StructureGenerateEvent.Cause cause, BoundingBox box, int cx, int cz);
    }

    private volatile PlaceGate placeGate;

    public void placeGate(PlaceGate g) { this.placeGate = g; }

    public PlaceGate placeGate() { return placeGate; }

    private volatile StartGate startGate;

    public void startGate(StartGate g) { this.startGate = g; }

    /** 새 시작점마다 플러그인에게 묻는 중인가. */
    public boolean askingStarts() {
        StartGate g = startGate;
        return g != null && g.active();
    }

    /** 같은 월드의 생성기를 갈아 끼울 때: 이벤트를 묻는 곳을 물려받는다. */
    public void gatesFrom(StructureEngine old) {
        startGate = old.startGate;
        placeGate = old.placeGate;
    }

    /** 시작점 하나에 대한 결정. 묻는 중이면 답이 아직 없다. */
    private record Decision(Thread by, java.util.concurrent.CompletableFuture<Boolean> answer) {}

    private record StartKey(String id, int chunkX, int chunkZ) {}

    private final Map<StartKey, Decision> decisions = new ConcurrentHashMap<>();

    /**
     * Paper ChunkGenerator.tryGenerateStructure 의 AsyncStructureSpawnEvent 자리: 거절된 시작점을 뺀다(다른 후보로 바꾸지 않는다).
     * 이 서버는 같은 시작점을 이웃 청크마다 다시 계산하므로 시작점마다 한 번만 묻고, 거절은 월드에 남겨({@link StructureReferences#refuse})
     * 서버를 다시 켜거나 플러그인이 빠진 뒤에도 옛 땅의 거절된 구조물이 새 땅에서 잘려 나오지 않게 한다.
     */
    public void dropRefused(List<StructureStart> out) {
        if (out.isEmpty()) return;
        if (references.anyRefused()) out.removeIf(s -> references.refused(s.structureId(), s.chunkX(), s.chunkZ()));
        StartGate gate = startGate;
        if (gate != null && gate.active()) out.removeIf(s -> !allowed(gate, s));
    }

    private boolean allowed(StartGate gate, StructureStart s) {
        StartKey key = new StartKey(s.structureId(), s.chunkX(), s.chunkZ());
        Decision mine = new Decision(Thread.currentThread(), new java.util.concurrent.CompletableFuture<>());
        Decision before = decisions.putIfAbsent(key, mine);
        if (before != null) {
            // 처리기 안에서 같은 시작점을 다시 물으면(구조물 찾기 등) 자기 답을 기다리지 않는다
            return !before.answer().isDone() && before.by() == Thread.currentThread() || before.answer().join();
        }
        boolean allow = true;
        try {
            // 이미 있는 시작점(저장됐거나 불러온 청크)은 다시 묻지 않는다 — 바닐라는 저장된 시작점을 읽는다
            StoredStarts stored = storedStarts;
            Set<String> ids = references.knownOrMinus(s.structureId(), s.chunkX(), s.chunkZ()) >= 0 || stored == null ? null : stored.at(s.chunkX(), s.chunkZ());
            if (ids != null) allow = ids.contains(s.structureId());
            else if (references.knownOrMinus(s.structureId(), s.chunkX(), s.chunkZ()) < 0) allow = gate.allow(s);
            if (!allow) references.refuse(s.structureId(), s.chunkX(), s.chunkZ());
        } finally {
            mine.answer().complete(allow);
            decisions.put(key, new Decision(null, mine.answer()));   // 물은 스레드를 붙들지 않는다
        }
        return allow;
    }

    /** createStructures 의 세트 하나 부분 — 가중치 순서로 하나를 고른다(세트마다 난수가 따로라 세트별로 떼어 계산해도 같다). */
    private void startsForSet(StructureRegistry.SetDef set, int cx, int cz, TerrainAccess terrain, List<StructureStart> out) {
        {
            List<StructureRegistry.Entry> list = set.entries();
            if (list.size() == 1) {
                tryGenerate(list.get(0), cx, cz, terrain, out);
                return;
            }
            ArrayList<StructureRegistry.Entry> pool = new ArrayList<>(list);
            WorldgenRandom r = new WorldgenRandom();
            r.setLargeFeatureSeed(seed, cx, cz);
            int total = 0;
            for (StructureRegistry.Entry e : pool) total += e.weight();
            while (!pool.isEmpty()) {
                int v = r.nextInt(total);
                int idx = 0;
                for (StructureRegistry.Entry e : pool) {
                    v -= e.weight();
                    if (v < 0) break;
                    idx++;
                }
                StructureRegistry.Entry chosen = pool.get(idx);
                if (tryGenerate(chosen, cx, cz, terrain, out)) break;
                pool.remove(idx);
                total -= chosen.weight();
            }
        }
    }

    /** 이 엔진의 월드가 이 구조물을 만들 수 있는 배치들(ChunkGeneratorStructureState.getPlacementsForStructure, 세트 id 순). */
    public List<StructureRegistry.SetDef> placementsFor(String structureId) {
        List<StructureRegistry.SetDef> out = new ArrayList<>();
        for (StructureRegistry.SetDef set : registry.sets().values()) {
            if (!possibleSet(set)) continue;
            for (StructureRegistry.Entry e : set.entries()) if (e.structureId().equals(structureId)) { out.add(set); break; }
        }
        return out;
    }

    private final Map<String, String> setStartCache = new ConcurrentHashMap<>();

    /**
     * 그 청크에서 이 세트가 실제로 만드는 구조물 id(없으면 null) — 배치 판정 + 생성과 같은 선택(StructureCheck + STRUCTURE_STARTS).
     * 위치만의 함수라 결과를 기억한다.
     */
    public String startOf(StructureRegistry.SetDef set, int cx, int cz, TerrainAccess terrain) {
        // 바닐라 ChunkStatusTasks.generateStructureStarts 는 generateStructures 가 꺼지면 시작점을 만들지 않는다 —
        // /locate·탐험 지도·엔더의 눈(StructureCheck 가 시작점 단계까지 만들어 읽음)도 찾지 못한다.
        // 단서: 바닐라는 예전에 구조물이 켜진 채 저장된 청크의 시작점은 디스크에서 읽어 찾는다(여기는 예측만 한다).
        if (!structuresEnabled) return null;
        if (!isStructureChunk(set, cx, cz)) return null;
        String key = set.id() + "/" + cx + "/" + cz;
        String cached = setStartCache.get(key);
        if (cached != null) return cached.isEmpty() ? null : cached;
        List<StructureStart> out = new ArrayList<>(1);
        startsForSet(set, cx, cz, terrain, out);
        keepStored(cx, cz, out);
        dropRefused(out);
        String id = out.isEmpty() ? "" : out.get(0).structureId();
        if (setStartCache.size() > (1 << 16)) setStartCache.clear();
        setStartCache.put(key, id);
        return id.isEmpty() ? null : id;
    }

    private volatile Set<String> onlyStructures;

    /** 테스트/진단용: 지정한 구조물만 생성(null = 전부). 옛 오라클 픽스처(특정 구조물만 켠 순정)와 비교할 때 쓴다. */
    public void restrictTo(Set<String> ids) { this.onlyStructures = ids; }

    /** generateForCommand 결과: 구조물 정의가 없음 / 아직 구현 안 됨 / 생성 실패(start=null) / 성공. */
    public record CommandStart(boolean known, boolean supported, StructureStart start) {}

    /**
     * 바닐라 Structure.generate(..., chunkPos, references=0, level, biome -> true) — /place structure 용.
     * 배치(structure set)·바이옴 판정 없이 그 청크를 시작점으로 조각을 만든다.
     */
    public CommandStart generateForCommand(String structureId, int cx, int cz, TerrainAccess terrain) {
        return generateFor(structureId, cx, cz, terrain, null);
    }

    /**
     * 바닐라 Structure.generate(..., chunkPos, references, level, biomeTest) — biomeTest 가 null 이면 모든 바이옴(biome -> true). 바닐라 차례대로
     * 시작 자리를 찾고(findGenerationPoint) 그 자리 바이옴(isValidBiome)을 본 뒤 조각을 만든다.
     */
    public CommandStart generateFor(String structureId, int cx, int cz, TerrainAccess terrain, java.util.function.Predicate<String> biomeTest) {
        StructureRegistry.Def def = registry.structure(structureId);
        if (def == null) return new CommandStart(false, false, null);
        StructureType type = typeOf(def);
        if (type == null) return new CommandStart(true, false, null);
        GenContext ctx = new GenContext(this, def, seed, cx, cz, terrain);
        Optional<StructureType.Stub> stub = type.findGenerationPoint(ctx);
        if (stub.isEmpty()) return new CommandStart(true, true, null);
        if (biomeTest != null && !biomeTest.test(terrain.biomeAt(stub.get().x(), stub.get().y(), stub.get().z()))) return new CommandStart(true, true, null);
        PiecesBuilder b = new PiecesBuilder();
        try {
            stub.get().generator().accept(b);
        } catch (StructureTemplate.MissingTemplateException e) {
            return new CommandStart(true, false, null);
        }
        if (b.isEmpty()) return new CommandStart(true, true, null);
        return new CommandStart(true, true, new StructureStart(def.id(), cx, cz, b.pieces(), def.terrainAdaptation(), type));
    }

    private boolean tryGenerate(StructureRegistry.Entry entry, int cx, int cz, TerrainAccess terrain, List<StructureStart> out) {
        StructureRegistry.Def def = registry.structure(entry.structureId());
        Set<String> only = onlyStructures;
        if (only != null && !only.contains(def.id())) return false;
        StructureType type = typeOf(def);
        if (type == null) return false;   // 미구현 구조물 — 구현될 때까지 생성하지 않는다
        GenContext ctx = new GenContext(this, def, seed, cx, cz, terrain);
        Optional<StructureType.Stub> stub = type.findGenerationPoint(ctx);
        if (stub.isEmpty()) return false;
        StructureType.Stub s = stub.get();
        String biome = terrain.biomeAt(s.x(), s.y(), s.z());
        if (!def.biomes().contains(biome)) return false;
        PiecesBuilder b = new PiecesBuilder();
        try {
            s.generator().accept(b);
        } catch (StructureTemplate.MissingTemplateException e) {
            if (warned.add(def.id())) System.err.println(Lang.t("structures.skipped", def.id(), e.getMessage()));
            return false;
        }
        if (b.isEmpty()) return false;
        out.add(new StructureStart(def.id(), cx, cz, b.pieces(), def.terrainAdaptation(), type));
        return true;
    }
}
