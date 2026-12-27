// 바닐라 비트일치 노이즈 지형 WorldSource. generateBlockIds + Aquifer 기반 블록 결정
package org.domi.furnace.server.world.gen;

import java.util.OptionalInt;

import org.domi.furnace.api.GameVersion;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.ChunkSection;
import org.domi.furnace.server.world.SpawnPoint;
import org.domi.furnace.server.world.gen.carver.CarvingMask;
import org.domi.furnace.server.world.gen.carver.OverworldCarvers;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;
import org.domi.furnace.server.world.gen.df.DensityFunction;
import org.domi.furnace.server.world.gen.feature.BiomeFeatureData;
import org.domi.furnace.server.world.gen.feature.FeaturePlacer;
import org.domi.furnace.server.world.gen.feature.FeatureSorter;
import org.domi.furnace.server.world.gen.feature.FeatureWorldView;
import org.domi.furnace.server.world.gen.pipeline.ChunkPipeline;
import org.domi.furnace.server.world.gen.structure.StructurePlacementCatalog;
import org.domi.furnace.server.world.gen.structure.StructureSetPlacement;
import org.domi.furnace.server.world.gen.surface.SurfaceSystem;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * NoiseChunk 밀도 엔진을 사용해 바닐라 1.21.1 오버월드 지형을 생성하는 WorldSource.
 *
 * 블록 결정 규칙 (바닐라 NoiseBasedChunkGenerator.doFill 동일):
 *   final_density > 0  → stone (defaultBlock)
 *   else y < lavaFloorY(-54) → lava
 *   else y < seaLevel(63)    → water (defaultFluid)
 *   else                     → air
 *
 * router/settings/ids 는 생성 시 한 번만 빌드하며 generate() 는 thread-safe.
 */
@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator")
public final class NoiseWorldSource implements WorldSource, org.domi.furnace.server.world.gen.structure.TerrainAccess {

    private final NoiseRouter router;
    private final NoiseSettings settings;
    private final BiomeSampler biomeSampler;
    private final SurfaceSystem surfaceSystem;
    private final String[] registryBiomeNames;
    private final int stoneId;
    private final int waterId;
    private final int lavaId;
    private final long seed;
    private final BlockRegistry reg;
    private final int biomeDirectBits;
    private final OverworldCarvers overworldCarvers;
    private final FeaturePlacer featurePlacer;
    private final StructurePlacementCatalog structurePlacementCatalog;
    private final org.domi.furnace.server.world.gen.structure.StructureEngine structureEngine;
    private final List<SpawnTarget> spawnTargets;
    private final ChunkPipeline pipeline;
    private volatile SpawnPoint defaultSpawn;
    /** 플러그인 월드젠 단계 훅(W3). null 이면 바닐라 그대로 — 아래 모든 훅 지점은 null 검사 하나만 더한다. */
    private volatile GenHooks genHooks;
    // worldSurfaceHeightAt 캐시 — 청크당 SURFACE 높이 256개(16x16)를 1회만 generate()로 계산해 재사용.
    // 키: (cx<<32)^cz, 값: lz*16+lx 인덱스의 (height-1). generate()는 seed+좌표만의 순수 함수라 메모이제이션 안전.
    // bounded LRU(256) — 무제한 ConcurrentHashMap이던 것을 pristine 캐시와 같은 이유로 bounded화.
    private static final int SURFACE_HEIGHT_CACHE_SIZE = 256;
    // baseBlock(getBaseColumn) 캐시 — 청크의 노이즈 단계 블록(noiseBlockIds). 표면 규칙은 넣지 않는다(바닐라 iterateNoiseColumn).
    private final Map<Long, int[]> terrainCache = java.util.Collections.synchronizedMap(
        new java.util.LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, int[]> eldest) {
                return size() > 24;
            }
        });
    private WorldgenData worldgenData;
    private final Map<Long, int[]> surfaceHeightCache = java.util.Collections.synchronizedMap(
        new java.util.LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, int[]> eldest) {
                return size() > SURFACE_HEIGHT_CACHE_SIZE;
            }
        });

    private NoiseWorldSource(NoiseRouter router, NoiseSettings settings, BiomeSampler biomeSampler,
                              SurfaceSystem surfaceSystem, String[] registryBiomeNames,
                              int stoneId, int waterId, int lavaId,
                              long seed, BlockRegistry reg, int biomeDirectBits, OverworldCarvers overworldCarvers,
                              FeaturePlacer featurePlacer, StructurePlacementCatalog structurePlacementCatalog,
                              org.domi.furnace.server.world.gen.structure.StructureEngine structureEngine,
                              List<SpawnTarget> spawnTargets, ChunkPipeline poolFrom) {
        this.router             = router;
        this.settings           = settings;
        this.biomeSampler       = biomeSampler;
        this.surfaceSystem      = surfaceSystem;
        this.registryBiomeNames = registryBiomeNames;
        this.stoneId            = stoneId;
        this.waterId            = waterId;
        this.lavaId             = lavaId;
        this.seed               = seed;
        this.reg                = reg;
        this.biomeDirectBits    = biomeDirectBits;
        this.overworldCarvers   = overworldCarvers;
        this.featurePlacer      = featurePlacer;
        this.structurePlacementCatalog = structurePlacementCatalog;
        this.structureEngine    = structureEngine;
        structureEngine.setRingTerrain(nativeTerrain());
        if (featurePlacer != null) {
            featurePlacer.setStructureEngine(structureEngine);
            structureEngine.setPlacedFeatureSource(id -> featurePlacer.biomeData().placedFeatureById(id));
        }
        this.spawnTargets       = spawnTargets;
        this.pipeline           = new ChunkPipeline(this, poolFrom);
    }

    /** 월드 높이(LevelHeightAccessor) — 최저 y 와 섹션 수. */
    public record LevelHeight(int minY, int sectionCount) {
        /** 기본 월드에서 그 차원의 높이(데이터 팩이 차원 타입을 바꿨으면 바뀐 것). */
        public static LevelHeight of(Dimension dim) { return org.domi.furnace.server.world.DimensionType.byLevelKey(dim.levelId).levelHeight(); }

        public int height() { return sectionCount * 16; }
    }

    /** 차원별 생성 설정 — 노이즈 설정 id, 바닐라 차원 높이(dimension_type — 데이터 팩이 없을 때), 바이옴 파라미터 목록. */
    public enum Dimension {
        OVERWORLD("minecraft:overworld", -64, 24, "biome_parameters.json", "minecraft:overworld", ""),
        NETHER("minecraft:nether", 0, 16, "biome_parameters_nether.json", "minecraft:the_nether", "DIM-1"),
        END("minecraft:end", 0, 16, null, "minecraft:the_end", "DIM1");

        final String noiseSettings;

        /** 이 차원의 바닐라 노이즈 설정 id(minecraft:overworld · nether · end). */
        public String noiseSettingsId() { return noiseSettings; }

        /** 차원(레벨) id. */
        public final String levelId;
        /** 월드 폴더 안의 차원 폴더(바닐라 DimensionType.getStorageFolder: 오버월드는 월드 폴더 자체). */
        public final String storageFolder;
        public final int minY;
        public final int sectionCount;
        final String biomeParameters;

        Dimension(String noiseSettings, int minY, int sectionCount, String biomeParameters, String levelId, String storageFolder) {
            this.noiseSettings = noiseSettings;
            this.levelId = levelId;
            this.storageFolder = storageFolder;
            this.minY = minY;
            this.sectionCount = sectionCount;
            this.biomeParameters = biomeParameters;
        }

        /** 이 차원의 저장 폴더(region/, entities/, poi/ 의 부모). */
        public java.nio.file.Path storageDir(java.nio.file.Path worldDir) {
            return storageFolder.isEmpty() ? worldDir : worldDir.resolve(storageFolder);
        }
    }

    /**
     * 오버월드 NoiseWorldSource 를 생성한다.
     *
     * @param seed       월드 시드
     * @param reg        블록 레지스트리 (state id 해석용)
     * @param registries 바이옴 레지스트리 (BiomeSampler 로드용)
     */
    public static NoiseWorldSource overworld(long seed, BlockRegistry reg, RegistrySet registries) {
        return create(Dimension.OVERWORLD, seed, reg, registries);
    }

    /** 오버월드 노이즈 설정 — 바닐라 월드 프리셋 normal/large_biomes/amplified 가 쓰는 noise_settings id. */
    public static final java.util.Set<String> OVERWORLD_NOISE_SETTINGS =
            java.util.Set.of("minecraft:overworld", "minecraft:large_biomes", "minecraft:amplified");

    /** 오버월드에 쓸 수 있는 노이즈 설정 id — 바닐라 셋이거나 데이터 팩이 정의한 것. */
    public static boolean knownNoiseSettings(String id) {
        return OVERWORLD_NOISE_SETTINGS.contains(id)
                || WorldgenPacks.current().item(WorldgenPacks.Kind.NOISE_SETTINGS, org.domi.furnace.server.data.ResourceId.parse(id)) != null;
    }

    /** level.dat 의 생성기 정의로 만든다(바닐라 프리셋에 없는 바이옴 배치·노이즈 설정). 데이터 팩이 그 차원을 정의하지 않았을 때만 부른다. */
    public static NoiseWorldSource of(Dimension dim, GeneratorSpec spec, long seed, BlockRegistry reg, RegistrySet registries) {
        return create(dim, spec.settingsId(), seed, reg, registries, null, spec.flat(), null, null, spec, null);
    }

    /** 데이터 팩이 더한 차원의 생성기 — 정의는 spec 뿐이고 높이는 그 차원 타입의 것이다. */
    public static NoiseWorldSource of(GeneratorSpec spec, long seed, BlockRegistry reg, RegistrySet registries, LevelHeight level) {
        return create(spec.family(), spec.settingsId(), seed, reg, registries, null, spec.flat(), null, null, spec, level);
    }

    /**
     * 오버월드를 지정한 noise_settings 로 만든다(바닐라 WorldPresets: large_biomes·amplified 는 같은 차원·바이옴 원천에
     * 노이즈 라우터만 다르다 — 큰 바이옴 기후 노이즈, 증폭 지형 depth/factor/jaggedness).
     */
    public static NoiseWorldSource overworld(long seed, BlockRegistry reg, RegistrySet registries, String noiseSettings) {
        return overworld(seed, reg, registries, noiseSettings, null);
    }

    /**
     * 바이옴 원천이 FixedBiomeSource 인 오버월드(바닐라 월드 프리셋 single_biome_surface — 노이즈 설정은 overworld, 바이옴은 plains 하나).
     * fixedBiome 이 null 이면 multi_noise. 모든 칸이 그 바이옴이라 가능한 바이옴 목록(지형지물 순서·구조물 후보)도 그것 하나다.
     */
    public static NoiseWorldSource overworld(long seed, BlockRegistry reg, RegistrySet registries, String noiseSettings, String fixedBiome) {
        if (!knownNoiseSettings(noiseSettings)) {
            throw new IllegalArgumentException("unsupported overworld noise settings: " + noiseSettings);
        }
        if (fixedBiome != null && registries.indexOf("minecraft:worldgen/biome", fixedBiome) < 0) {
            throw new IllegalArgumentException("unknown biome: " + fixedBiome);
        }
        return create(Dimension.OVERWORLD, noiseSettings, seed, reg, registries, fixedBiome);
    }

    /**
     * 바닐라 FlatLevelGeneratorSettings: 층(아래부터), 바이옴, 지형지물(features)·호수(lakes) 켜짐, structure_overrides(null = 레지스트리 전부).
     */
    public record FlatSpec(List<SuperflatWorldSource.Layer> layers, String biome, boolean features, boolean lakes, List<String> structureOverrides) {}

    /**
     * 평지 생성기(바닐라 FlatLevelSource): 노이즈 대신 층을 쌓고 카버·표면 규칙이 없다. 바이옴은 FixedBiomeSource 하나.
     * 지형지물은 adjustGenerationSettings 로 바꾼 그 바이옴 목록(호수·features·fill_layer)을 같은 장식 경로로 돌린다.
     * 생성 문맥은 FlatLevelSource 값: getMinY 0, getGenDepth 384, getSeaLevel -63.
     */
    public static NoiseWorldSource flat(long seed, BlockRegistry reg, RegistrySet registries, FlatSpec spec) {
        return flat(seed, reg, registries, spec, null);
    }

    /**
     * {@link #flat(long, BlockRegistry, RegistrySet, FlatSpec)} 의 바이옴 원천을 플러그인 공급자로(T-210, CraftBukkit 의
     * {@code new FlatLevelSource(settings, CustomWorldChunkManager)}). 공급자는 기후 0 으로 불리고(평지 RandomState 는 dummy 라우터),
     * 평지 바이옴이 아닌 바이옴에는 그 바이옴의 지형지물이 놓인다(adjustGenerationSettings). provider 가 null 이면 FixedBiomeSource.
     */
    public static NoiseWorldSource flat(long seed, BlockRegistry reg, RegistrySet registries, FlatSpec spec,
                                        org.domi.furnace.api.worldgen.BiomeProvider provider) {
        return flat(seed, reg, registries, spec, provider, null);
    }

    /** level 은 월드 높이(null 이면 오버월드 것). */
    public static NoiseWorldSource flat(long seed, BlockRegistry reg, RegistrySet registries, FlatSpec spec,
                                        org.domi.furnace.api.worldgen.BiomeProvider provider, LevelHeight level) {
        if (registries.indexOf("minecraft:worldgen/biome", spec.biome()) < 0) throw new IllegalArgumentException("unknown biome: " + spec.biome());
        return create(Dimension.OVERWORLD, "minecraft:overworld", seed, reg, registries, provider != null ? null : spec.biome(), spec, null, provider, null, level);
    }

    /**
     * 노이즈 생성기에 플러그인 바이옴 공급자를 단다(T-210). noiseSettings 는 그 차원의 노이즈 설정(오버월드면 {@link #OVERWORLD_NOISE_SETTINGS} 중 하나),
     * provider 가 null 이면 {@link #create(Dimension, long, BlockRegistry, RegistrySet)}·{@link #overworld} 와 같다(fixedBiome 은 공급자가 없을 때만).
     */
    public static NoiseWorldSource create(Dimension dim, String noiseSettings, long seed, BlockRegistry reg, RegistrySet registries, String fixedBiome,
                                          org.domi.furnace.api.worldgen.BiomeProvider provider) {
        return create(dim, noiseSettings, seed, reg, registries, fixedBiome, provider, null);
    }

    /** level 은 월드 높이(null 이면 그 차원 것). */
    public static NoiseWorldSource create(Dimension dim, String noiseSettings, long seed, BlockRegistry reg, RegistrySet registries, String fixedBiome,
                                          org.domi.furnace.api.worldgen.BiomeProvider provider, LevelHeight level) {
        if (dim == Dimension.OVERWORLD && !knownNoiseSettings(noiseSettings)) {
            throw new IllegalArgumentException("unsupported overworld noise settings: " + noiseSettings);
        }
        if (dim != Dimension.OVERWORLD && !dim.noiseSettings.equals(noiseSettings)) {
            throw new IllegalArgumentException("unsupported " + dim + " noise settings: " + noiseSettings);
        }
        if (provider == null && fixedBiome != null && registries.indexOf("minecraft:worldgen/biome", fixedBiome) < 0) {
            throw new IllegalArgumentException("unknown biome: " + fixedBiome);
        }
        return create(dim, noiseSettings, seed, reg, registries, provider != null ? null : fixedBiome, null, null, provider, null, level);
    }

    /** FlatLevelSource 의 생성 문맥 값(ChunkGenerator.getMinY / getGenDepth / getSeaLevel). */
    private static final int FLAT_MIN_Y = 0, FLAT_GEN_DEPTH = 384, FLAT_SEA_LEVEL = -63;

    /** 한 바이옴이 모든 기후 범위를 덮는 파라미터 목록(biome_parameters 형식) — FixedBiomeSource 와 같은 결과를 multi-noise 경로로 얻는다. */
    static JsonArray fixedBiomeParameters(String biome) {
        JsonObject e = new JsonObject();
        e.addProperty("biome", biome);
        for (String key : new String[] {"temperature", "humidity", "continentalness", "erosion", "depth", "weirdness"}) {
            JsonArray range = new JsonArray();
            range.add(-1_000_000L);
            range.add(1_000_000L);
            e.add(key, range);
        }
        e.addProperty("offset", 0L);
        JsonArray arr = new JsonArray();
        arr.add(e);
        return arr;
    }

    public static NoiseWorldSource nether(long seed, BlockRegistry reg, RegistrySet registries) {
        return create(Dimension.NETHER, seed, reg, registries);
    }

    public static NoiseWorldSource end(long seed, BlockRegistry reg, RegistrySet registries) {
        return create(Dimension.END, seed, reg, registries);
    }

    public static NoiseWorldSource create(Dimension dim, long seed, BlockRegistry reg, RegistrySet registries) {
        return create(dim, dim.noiseSettings, seed, reg, registries);
    }

    private static NoiseWorldSource create(Dimension dim, String noiseSettingsId, long seed, BlockRegistry reg, RegistrySet registries) {
        return create(dim, noiseSettingsId, seed, reg, registries, null);
    }

    private static NoiseWorldSource create(Dimension dim, String noiseSettingsId, long seed, BlockRegistry reg, RegistrySet registries, String fixedBiome) {
        return create(dim, noiseSettingsId, seed, reg, registries, fixedBiome, (FlatSpec) null);
    }

    private static NoiseWorldSource create(Dimension dim, String noiseSettingsId, long seed, BlockRegistry reg, RegistrySet registries, String fixedBiome,
                                           FlatSpec flat) {
        return create(dim, noiseSettingsId, seed, reg, registries, fixedBiome, flat, null, null);
    }

    private static NoiseWorldSource create(Dimension dim, String noiseSettingsId, long seed, BlockRegistry reg, RegistrySet registries, String fixedBiome,
                                           FlatSpec flat, ChunkPipeline poolFrom, org.domi.furnace.api.worldgen.BiomeProvider biomeProvider) {
        return create(dim, noiseSettingsId, seed, reg, registries, fixedBiome, flat, poolFrom, biomeProvider, null, null);
    }

    /**
     * levelSpec: level.dat 이 적은 생성기 정의(바닐라 프리셋이면 null). 데이터 팩의 차원 정의가 있으면 받은 설정 전부보다 그것이 먼저다.
     * lv: 월드 높이(null 이면 기본 월드의 그 차원 것 — 데이터 팩이 바꿨을 수 있다).
     */
    private static NoiseWorldSource create(Dimension dim, String noiseSettingsId, long seed, BlockRegistry reg, RegistrySet registries, String fixedBiome,
                                           FlatSpec flat, ChunkPipeline poolFrom, org.domi.furnace.api.worldgen.BiomeProvider biomeProvider,
                                           GeneratorSpec levelSpec, LevelHeight lv) {
        if (lv == null) lv = LevelHeight.of(dim);
        WorldgenData data = WorldgenData.load("worldgen/" + GameVersion.RESOURCE_TAG);
        // levelSpec 은 팩이 그 차원을 정의하지 않은 level.dat 의 정의이거나, 팩이 더한 차원 자기 정의다
        GeneratorSpec spec = levelSpec != null ? levelSpec : GeneratorSpec.fromPacks(dim, data, registries);
        if (spec != null) {
            noiseSettingsId = spec.settingsId();
            flat = spec.flat();
            fixedBiome = flat != null && biomeProvider == null ? flat.biome() : null;
            if (spec.inlineSettings() != null) data.inlineNoiseSettings(noiseSettingsId, spec.inlineSettings());
        }
        GeneratorSpec.Biomes source0 = spec == null ? null : spec.biomes();   // 평지면 null — 바이옴 하나
        JsonObject settingsJson = data.noiseSettings(noiseSettingsId);
        NoiseSettings settings = NoiseSettings.fromJson(noiseSettingsId, settingsJson);
        // WorldGenerationContext: minGenY = max(차원 min, 생성기 min), genDepth = min(차원 높이, 노이즈 높이)
        int genMinY = Math.max(lv.minY(), flat != null ? FLAT_MIN_Y : settings.minY());
        int genDepth = Math.min(lv.height(), flat != null ? FLAT_GEN_DEPTH : settings.height());
        settings = settings.clampTo(lv.minY(), lv.height());
        NoiseRouter router = NoiseRouter.build(data, settings, seed);
        // 차원이 노이즈 범위보다 넓으면 그 밖의 쿼트에도 바이옴이 있다(장식 목록도 거기서 고른다) — 노이즈 청크의 기후 표에는 없는 자리다.
        // 네더·엔드 기본값(노이즈 128칸)은 기후가 y 에 매이지 않아 표로 충분하다.
        if (settings.minY() != lv.minY() || settings.height() < lv.height()
                && (!noiseSettingsId.equals(dim.noiseSettingsId()) || !lv.equals(LevelHeight.of(dim)))) router.useExactClimate();

        int stoneId = NoiseSettings.state(reg, settingsJson, "default_block");  // overworld stone, nether netherrack
        int waterId = NoiseSettings.state(reg, settingsJson, "default_fluid");  // 기본 유체(네더는 용암)
        int lavaId  = reg.defaultStateId("minecraft:lava");

        JsonArray params = source0 != null ? source0.params() : switch (dim) {
            case OVERWORLD -> fixedBiome != null ? fixedBiomeParameters(fixedBiome) : data.biomeParameters();
            case NETHER -> data.resourceArray(dim.biomeParameters);
            case END -> endBiomeList();
        };
        // 플러그인 바이옴 공급자(CraftBukkit CustomWorldChunkManager): 바이옴 원천 자리만 바꾼다 — 노이즈 설정·지형은 그대로
        // 평지는 기후 0(바닐라 평지의 RandomState 는 NoiseGeneratorSettings.dummy())
        ProvidedBiomes provided = biomeProvider == null ? null : new ProvidedBiomes(biomeProvider, registries, flat != null ? null : router);
        BiomeSampler biomeSampler = provided != null ? BiomeSampler.provided(provided, lv.sectionCount(), lv.minY())
                                  : source0 != null ? BiomeSampler.of(source0, registries, router, lv.sectionCount(), lv.minY())
                                  : dim == Dimension.END ? BiomeSampler.theEnd(registries, router, lv.sectionCount())
                                                         : BiomeSampler.load(params, registries, lv.sectionCount()).minY(lv.minY());

        java.util.List<String> biomeEntries = registries.entries("minecraft:worldgen/biome");
        String[] registryBiomeNames = biomeEntries.toArray(new String[0]);
        int biomeCount = registryBiomeNames.length;
        int biomeDirectBits = Math.max(1, 32 - Integer.numberOfLeadingZeros(biomeCount - 1));
        SurfaceSystem surfaceSystem = SurfaceSystem.create(data, settings, reg, seed,
            registryBiomeNames, biomeSampler, router);

        // FeatureSorter index는 vanilla possibleBiomes() 순서에 의존(=파라미터 목록 첫등장 distinct).
        // registry 전체 순서를 쓰면 다른 차원 biome이 섞여 광석 index가 어긋난다.
        List<String> possible = provided != null ? provided.possible() : possibleBiomeOrder(params, registries);
        // 바닐라 차원은 모든 바이옴의 카버가 같다 — 팩이 바이옴·카버나 바이옴 배치를 바꿨을 때만 바이옴 정의에서 읽는다
        boolean ownCarvers = source0 != null || data.packs().touches(WorldgenPacks.Kind.BIOME, WorldgenPacks.Kind.CONFIGURED_CARVER);
        OverworldCarvers overworldCarvers = flat != null ? OverworldCarvers.none()
            : ownCarvers ? OverworldCarvers.forBiomes(data, possible, biomeEntries) : switch (dim) {
            case OVERWORLD -> OverworldCarvers.load();
            case NETHER -> OverworldCarvers.loadNether();
            case END -> OverworldCarvers.none();
        };
        // 바닐라는 possibleBiomes 의 바이옴에만 adjustGenerationSettings 를 부른다: 공급자 목록에 평지 바이옴이 없으면 층을 지우지 않는다
        FlatLayers flatLayers = flat != null ? FlatLayers.of(flat, reg, provided == null || possible.contains(flat.biome())) : null;
        FeaturePlacer featurePlacer = loadFeaturePlacer(data, possible, biomeEntries, reg, seed, genMinY, genDepth, flat != null ? FLAT_GEN_DEPTH : settings.ownHeight(),
                flat != null ? FLAT_SEA_LEVEL : settings.seaLevel(), router, flatLayers == null ? null : b -> flatLayers.generationSteps(data, b));
        StructurePlacementCatalog structurePlacementCatalog = StructurePlacementCatalog.load(data);
        List<SpawnTarget> spawnTargets = loadSpawnTargets(settingsJson);
        org.domi.furnace.server.world.gen.structure.StructureEngine structureEngine =
            new org.domi.furnace.server.world.gen.structure.StructureEngine(reg, seed, new java.util.HashSet<>(possible));

        structureEngine.setBiomeRegistryNames(registryBiomeNames);
        // 평지: FlatLevelSource.createState — structure_overrides 의 세트만(없으면 레지스트리 전부)
        if (flat != null && flat.structureOverrides() != null) structureEngine.setAllowedSets(new java.util.HashSet<>(flat.structureOverrides()));
        // ChunkGeneratorStructureState.createForFlat: concentricRingsSeed = 0(요새 링이 시드와 무관)
        if (flat != null) structureEngine.setConcentricRingsSeed(0L);
        NoiseWorldSource source = new NoiseWorldSource(router, settings, biomeSampler, surfaceSystem,
                                    registryBiomeNames, stoneId, waterId, lavaId,
                                    seed, reg, biomeDirectBits, overworldCarvers,
                                    featurePlacer, structurePlacementCatalog, structureEngine, spawnTargets, poolFrom);
        source.worldgenData = data;
        source.noiseSettingsId = noiseSettingsId;
        source.registries = registries;
        source.flatSpec = flat;
        source.levelSpec = levelSpec;
        source.dimension = dim;
        source.levelMinY = lv.minY();
        source.levelSections = lv.sectionCount();
        surfaceSystem.attachChunkBiomes(source.chunkBiomeSource(), lv.minY(), lv.height());
        source.flatLayers = flatLayers;
        source.biomeSourceJson = source0 != null ? source0.source() : biomeSourceJson(dim, fixedBiome);
        source.fixedBiomeName = provided != null ? null : fixedBiome;
        source.biomeProvider = biomeProvider;
        if (flatLayers != null) source.flatBiomeId = registries.indexOf("minecraft:worldgen/biome", flat.biome());
        return source;
    }

    private Dimension dimension = Dimension.OVERWORLD;
    /** 월드 높이(차원 타입의 min_y, height / 16) — 노이즈가 채우는 높이보다 클 수 있고 나머지는 공기다. */
    private int levelMinY, levelSections;
    // 만든 설정(freshCopy 가 같은 것을 다시 만든다)
    private String noiseSettingsId;
    private RegistrySet registries;
    private FlatSpec flatSpec;
    private GeneratorSpec levelSpec;
    private JsonObject biomeSourceJson;

    /** 바닐라 생성기 정의의 biome_source(바이옴 원천 코덱의 꼴). 플러그인 바이옴 공급자가 있어도 그 밑의 원래 원천이다. */
    public JsonObject biomeSourceJson() { return biomeSourceJson; }

    /** 생성기 정의가 없는 월드의 biome_source: 바이옴 하나로 고정했으면 fixed, 아니면 그 차원의 바닐라 프리셋. */
    private static JsonObject biomeSourceJson(Dimension dim, String fixedBiome) {
        return fixedBiome != null ? fixedBiomeSourceJson(fixedBiome) : switch (dim) {
            case OVERWORLD -> biomeSourceJson("multi_noise", "preset", "minecraft:overworld");
            case NETHER -> biomeSourceJson("multi_noise", "preset", "minecraft:nether");
            case END -> biomeSourceJson("the_end", null, null);
        };
    }

    /** 바이옴 하나로 고정한 바이옴 원천(바닐라 FixedBiomeSource). */
    public static JsonObject fixedBiomeSourceJson(String biome) { return biomeSourceJson("fixed", "biome", biome); }

    private static JsonObject biomeSourceJson(String type, String key, String value) {
        JsonObject o = new JsonObject();
        o.addProperty("type", "minecraft:" + type);
        if (key != null) o.addProperty(key, value);
        return o;
    }

    /** 이 생성기가 읽은 노이즈 설정 JSON(생성기 정의에 바로 적은 것이면 그것). */
    public JsonObject noiseSettingsJson() { return worldgenData.noiseSettings(noiseSettingsId); }

    /** 평지 생성기의 설정(평지가 아니면 null). */
    public FlatSpec flatSpec() { return flatSpec; }

    /**
     * 같은 설정·새 시드의 처음 상태 생성기(T-203 임시 월드). 시드에 매인 부분(노이즈 라우터·표면·지형지물·구조물 배치)은 새로 만들고,
     * 생성 풀은 이 생성기 것을 같이 쓴다. 구조물 켬/끔과 플러그인 월드젠 훅(새 시드로)을 옮긴다.
     */
    @Override
    public NoiseWorldSource freshCopy(long newSeed) { return freshCopy(newSeed, biomeProvider); }

    /** {@link #freshCopy(long)} 에 바이옴 원천만 biomes 로(null 이면 이 생성기 것 — 공급자가 없으면 바닐라 바이옴 원천). 평지면 같은 층·공급자로 다시 만든다(T-210 flat 과 같다). */
    @Override
    public NoiseWorldSource freshCopy(long newSeed, org.domi.furnace.api.worldgen.BiomeProvider biomes) {
        org.domi.furnace.api.worldgen.BiomeProvider p = biomes != null ? biomes : biomeProvider;
        NoiseWorldSource n = create(dimension, noiseSettingsId, newSeed, reg, registries, p != null ? null : fixedBiomeName, flatSpec, pipeline, p, levelSpec, new LevelHeight(levelMinY, levelSections));
        n.structureEngine().setStructuresEnabled(structureEngine.structuresEnabled());
        n.structureEngine().templateManager(structureEngine.templateManager());
        n.structureEngine().seedsOf(structureEngine);
        n.surfaceSystem().flatBedrockOf(surfaceSystem);
        if (featurePlacer != null && n.featurePlacer != null) n.featurePlacer.featureSeedsOf(featurePlacer);
        GenHooks h = genHooks;
        if (h != null) n.generationHooks(h.reseeded(newSeed));
        return n;
    }

    private volatile NoiseWorldSource vanillaBiomes;

    /** 플러그인 공급자·바꿔 낀 생성기가 없을 때의 바닐라 바이옴 원천(Paper World#vanillaBiomeProvider). 바꾼 것이 없으면 자기 자신. */
    public NoiseWorldSource vanillaBiomeSource() {
        if (biomeProvider == null && override == null) return this;
        NoiseWorldSource v = vanillaBiomes;
        if (v == null) {
            synchronized (this) {
                v = vanillaBiomes;
                if (v == null) vanillaBiomes = v = create(dimension, noiseSettingsId, seed, reg, registries, null, flatSpec, pipeline, null, levelSpec, new LevelHeight(levelMinY, levelSections));
            }
        }
        return v;
    }

    // 최근 만든 청크의 바이옴 배열(sampleChunk 결과 사본) — 이웃 청크 표면 규칙이 바닐라처럼 "이웃 청크에 저장된 바이옴"을 읽을 때 쓴다.
    // 순수 함수 결과라 언제 비워도 되고, 없으면 그 quart 만 다시 검색한다(SurfaceSystem.storedBiome).
    private static final int CHUNK_BIOME_CACHE_SIZE = 512;
    private final Map<Long, int[]> chunkBiomeCache = java.util.Collections.synchronizedMap(
        new java.util.LinkedHashMap<>(64, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, int[]> eldest) {
                return size() > CHUNK_BIOME_CACHE_SIZE;
            }
        });

    private SurfaceSystem.ChunkBiomes chunkBiomeSource() {
        return new SurfaceSystem.ChunkBiomes() {
            @Override public int[] cached(int chunkX, int chunkZ) { return chunkBiomeCache.get(chunkKey(chunkX, chunkZ)); }

            @Override public int[] compute(int chunkX, int chunkZ) {
                int[] a = cached(chunkX, chunkZ);
                if (a != null) return a;
                a = sampleBiomes(chunkX, chunkZ);
                int[] prev = chunkBiomeCache.putIfAbsent(chunkKey(chunkX, chunkZ), a);
                return prev != null ? prev : a;
            }
        };
    }
    /**
     * 새로 생성한 청크에 저장될 바이옴(= sampleChunk 결과)의 그 quart — 바닐라가 이웃 청크 바이옴을 읽을 때(WorldGenRegion·로드된 이웃의
     * ChunkAccess.getNoiseBiome) 보는 값. quart y 는 차원 높이 범위로 죈다. 힌트 없는 R-트리 검색(sampleQuart)은 거리 동률에서 저장값과 다를 수
     * 있어, 동률이면 그 청크의 sampleChunk 배열을 읽는다(SurfaceSystem.storedBiome 과 같은 방식). 아무 스레드.
     */
    public String storedBiomeAtQuart(int qx, int qy, int qz) {
        int dq0 = levelMinY >> 2, dqN = levelSections * 4;
        int y = Math.max(dq0, Math.min(dq0 + dqN - 1, qy));
        ReplacedGenerator o = override;
        if (o != null) return o.noiseBiome(qx, y, qz);
        int id = biomeSampler.sampleQuartUnique(qx, y, qz, router);
        if (id == Integer.MIN_VALUE) id = chunkBiomeSource().compute(qx >> 2, qz >> 2)[((y - dq0) * 4 + (qz & 3)) * 4 + (qx & 3)];
        return id >= 0 && id < registryBiomeNames.length ? registryBiomeNames[id] : null;
    }

    /** 평지 생성기의 층(null 이면 노이즈 생성기). */
    private FlatLayers flatLayers;
    private int flatBiomeId;
    /** FixedBiomeSource 바이옴(평지·single_biome_surface), multi_noise 면 null. */
    private String fixedBiomeName;
    /** 플러그인 바이옴 공급자(T-203 3단계, 없으면 null). */
    private org.domi.furnace.api.worldgen.BiomeProvider biomeProvider;

    public org.domi.furnace.api.worldgen.BiomeProvider biomeProvider() { return biomeProvider; }

    @Override public String fixedBiome() { return dimension == Dimension.OVERWORLD ? fixedBiomeName : null; }

    @Override public int levelMinY() { return levelMinY; }

    @Override public int levelMaxY() { return levelMinY + levelSections * 16; }

    /** 평지 생성기(FlatLevelSource)인가. */
    public boolean isFlat() { return flatLayers != null; }

    /** 평지 바이옴의 레지스트리 id(평지가 아니면 -1). */
    public int flatBiomeId() { return flatLayers != null ? flatBiomeId : -1; }

    /** 평지: 맨 위 층 바로 위 y(스폰 기준 — 예전 SuperflatWorldSource.surfaceY 와 같다). */
    public int flatSurfaceY() { return levelMinY + Math.min(flatLayers.states().length, levelSections * 16); }

    /**
     * 평지 층(FlatLevelGeneratorSettings.getLayers): 아래부터 펼친 상태. adjustGenerationSettings 가 MOTION_BLOCKING 이 아닌 층을
     * null(여기서는 -1)로 지우고 fill_layer 지형지물로 옮긴다 — 바닐라는 이 목록을 그 자리에서 바꾸고 ChunkGenerator.validate 가
     * 생성 전에 그것을 부른다(가정: 생성 전 validate). 그래서 노이즈 채우기는 지운 층을 건너뛴다.
     */
    record FlatLayers(FlatSpec spec, int[] states, int[] filled, boolean voidGen) {
        /** adjusted: 평지 바이옴으로 adjustGenerationSettings 가 불렸는가(possibleBiomes 에 평지 바이옴이 있을 때). */
        static FlatLayers of(FlatSpec spec, BlockRegistry reg, boolean adjusted) {
            // 월드 높이로 자르지 않는다: 바닐라 getLayers 는 층 전체(높이 합 최대 4064)이고 voidGen·fill_layer 도 그 목록으로 정한다.
            // 채우기·높이 계산이 월드 높이에서 멈춘다.
            java.util.List<Integer> col = new ArrayList<>();
            for (SuperflatWorldSource.Layer l : spec.layers()) {
                int st = reg.defaultStateId(l.block());
                for (int i = 0; i < l.height(); i++) col.add(st);
            }
            int[] states = col.stream().mapToInt(Integer::intValue).toArray();
            int air = reg.defaultStateId("minecraft:air");
            boolean voidGen = true;   // 모든 층이 공기(Blocks.AIR)면 — 층이 없어도 참(allMatch)
            for (int st : states) if (st != air) { voidGen = false; break; }
            int[] filled = states.clone();
            if (adjusted) {
                for (int i = 0; i < filled.length; i++) if (!org.domi.furnace.server.world.ChunkColumn.motionBlocking(filled[i])) filled[i] = -1;
            }
            return new FlatLayers(spec, states, filled, voidGen);
        }

        /** adjustGenerationSettings(바이옴): 평지 바이옴이 아니면 null(바이옴 JSON 그대로). */
        List<List<Object>> generationSteps(WorldgenData data, String biome) {
            if (!biome.equals(spec.biome())) return null;
            List<List<Object>> steps = new ArrayList<>();
            for (int i = 0; i < org.domi.furnace.server.world.gen.feature.BiomeFeatureData.STEP_COUNT; i++) steps.add(new ArrayList<>());
            final int lakes = 1, undergroundStructures = 3, surfaceStructures = 4, topLayer = 10;
            if (spec.lakes()) {
                steps.get(lakes).add("minecraft:lake_lava_underground");
                steps.get(lakes).add("minecraft:lake_lava_surface");
            }
            boolean place = (!voidGen || biome.equals("minecraft:the_void")) && spec.features();
            if (place) {
                JsonArray features = data.biome(biome).getAsJsonArray("features");
                for (int i = 0; features != null && i < features.size(); i++) {
                    if (i == undergroundStructures || i == surfaceStructures || (spec.lakes() && i == lakes)) continue;
                    for (com.google.gson.JsonElement f : features.get(i).getAsJsonArray()) steps.get(i).add(f.getAsString());
                }
            }
            for (int i = 0; i < states.length; i++) {
                if (filled[i] < 0) {
                    steps.get(topLayer).add(new org.domi.furnace.server.world.gen.feature.PlacedFeature(
                            new org.domi.furnace.server.world.gen.feature.FillLayerFeature(i, states[i]), List.of()));
                }
            }
            return steps;
        }
    }

    /** TheEndBiomeSource.possibleBiomes 순서(the_end, highlands, midlands, small islands, barrens) — 파라미터 목록 형식으로. */
    static JsonArray endBiomeList() {
        JsonArray a = new JsonArray();
        for (String b : new String[]{"minecraft:the_end", "minecraft:end_highlands", "minecraft:end_midlands", "minecraft:small_end_islands", "minecraft:end_barrens"}) {
            JsonObject o = new JsonObject();
            o.addProperty("biome", b);
            a.add(o);
        }
        return a;
    }

    public Dimension dimension() { return dimension; }

    // 측정·동일성 도구용(NoiseIdentityBench)
    NoiseRouter router() { return router; }
    NoiseSettings noiseSettings() { return settings; }

    /** 이 생성기의 노이즈 설정 id(예: "minecraft:overworld", "minecraft:large_biomes") — 호환 계층 RandomState 가 같은 설정으로 만든다. */
    public String noiseSettingsId() { return settings.name(); }
    BiomeSampler biomeSampler() { return biomeSampler; }

    /** vanilla possibleBiomes() 순서 = biome_parameters.json 의 biome 첫등장 distinct (registry 존재만). */
    private static List<String> possibleBiomeOrder(JsonArray params, RegistrySet registries) {
        java.util.LinkedHashSet<String> seen = new java.util.LinkedHashSet<>();
        for (com.google.gson.JsonElement el : params) {
            String name = el.getAsJsonObject().get("biome").getAsString();
            if (registries.indexOf("minecraft:worldgen/biome", name) < 0) continue;
            seen.add(name);
        }
        return new java.util.ArrayList<>(seen);
    }

    private static FeaturePlacer loadFeaturePlacer(
            WorldgenData data, List<String> possibleBiomes, List<String> registryOrder, BlockRegistry reg, long seed,
            int genMinY, int genDepth, int generatorDepth, int seaLevel, NoiseRouter router,
            java.util.function.Function<String, List<List<Object>>> stepsOf) {
        try {
            BiomeFeatureData biomeFeatureData = BiomeFeatureData.load(data, possibleBiomes, registryOrder, reg, genMinY, genDepth, generatorDepth, seaLevel, stepsOf);
            return new FeaturePlacer(seed, biomeFeatureData, FeatureSorter.build(biomeFeatureData), reg, router.random());
        } catch (IllegalArgumentException e) {
            if (e.getMessage() != null && e.getMessage().startsWith("Worldgen resource not found:")) {
                return null;
            }
            throw e;
        }
    }

    public SpawnPoint defaultSpawn() {
        SpawnPoint cached = defaultSpawn;
        if (cached != null) return cached;
        synchronized (this) {
            if (defaultSpawn == null) defaultSpawn = computeDefaultSpawn();
            return defaultSpawn;
        }
    }

    private volatile SpawnPoint dimensionSpawn;

    /**
     * Paper 는 네더·엔드 월드에도 따로 바닐라 setInitialSpawn 을 돌린다(플러그인의 {@code World#getSpawnLocation} 으로 보인다).
     * ceiling(네더)은 지형 높이 대신 생성기 스폰 높이 64 에서 내려가며 찾는다. 처음 부를 때 한 번 청크를 만들어 계산한다.
     */
    public SpawnPoint dimensionSpawn(boolean ceiling) {
        SpawnPoint cached = dimensionSpawn;
        if (cached != null) return cached;
        synchronized (this) {
            if (dimensionSpawn == null) dimensionSpawn = computeSpawn(ceiling, true);
            return dimensionSpawn;
        }
    }

    private SpawnPoint computeDefaultSpawn() { return computeSpawn(false, false); }

    private SpawnPoint computeSpawn(boolean ceiling, boolean carve) {
        SpawnSearchResult climateSpawn = findClimateSpawnPosition();
        int spawnChunkX = Math.floorDiv(climateSpawn.x(), 16);
        int spawnChunkZ = Math.floorDiv(climateSpawn.z(), 16);

        int fallbackX = spawnChunkX * 16 + 8;
        int fallbackY = 64;
        int fallbackZ = spawnChunkZ * 16 + 8;
        SpawnPoint fallback = new SpawnPoint(fallbackX, fallbackY, fallbackZ, 0.0f);

        int j = 0;
        int k = 0;
        int l = 0;
        int i1 = -1;
        for (int j1 = 0; j1 < 121; j1++) {
            if (j >= -5 && j <= 5 && k >= -5 && k <= 5) {
                SpawnPoint safe = getSpawnPosInChunk(spawnChunkX + j, spawnChunkZ + k, ceiling, carve);
                if (safe != null) return safe;
            }

            if (j == k || (j < 0 && j == -k) || (j > 0 && j == 1 - k)) {
                int k1 = l;
                l = -i1;
                i1 = k1;
            }

            j += l;
            k += i1;
        }

        return fallback;
    }

    private SpawnPoint getSpawnPosInChunk(int chunkX, int chunkZ, boolean ceiling, boolean carve) {
        Generated generated = generateWithBiomes(chunkX, chunkZ);
        // 바닐라 setInitialSpawn 은 다 만든 청크를 본다 — 동굴이 깎은 칸까지 맞춰야 네더 값이 같다
        if (carve) applyCarvers(generated, chunkX, chunkZ);
        ChunkColumn col = generated.col();
        int minX = chunkX * 16;
        int minZ = chunkZ * 16;
        for (int x = minX; x <= minX + 15; x++) {
            for (int z = minZ; z <= minZ + 15; z++) {
                SpawnPoint pos = getOverworldRespawnPos(col, x, z, ceiling);
                if (pos != null) return pos;
            }
        }
        return null;
    }

    private SpawnPoint getOverworldRespawnPos(ChunkColumn col, int blockX, int blockZ, boolean ceiling) {
        int lx = blockX & 15;
        int lz = blockZ & 15;
        int motionBlocking = ceiling ? 64 : height(col, lx, lz, HeightKind.MOTION_BLOCKING);   // PlayerRespawnLogic: 천장 차원은 생성기 스폰 높이
        if (motionBlocking < settings.minY()) return null;

        int worldSurface = height(col, lx, lz, HeightKind.WORLD_SURFACE);
        int oceanFloor = height(col, lx, lz, HeightKind.OCEAN_FLOOR);
        if (worldSurface <= motionBlocking && worldSurface > oceanFloor) return null;

        for (int y = motionBlocking + 1; y >= settings.minY(); y--) {
            int state = col.getBlock(lx, y, lz);
            if (isFluid(state)) break;
            if (isSolid(state)) return new SpawnPoint(blockX, y + 1, blockZ, 0.0f);
        }
        return null;
    }

    private int height(ChunkColumn col, int lx, int lz, HeightKind kind) {
        int maxY = settings.minY() + settings.height() - 1;
        for (int y = maxY; y >= settings.minY(); y--) {
            int state = col.getBlock(lx, y, lz);
            boolean hit = switch (kind) {
                case WORLD_SURFACE, MOTION_BLOCKING -> !ChunkSection.isAir(state);
                case OCEAN_FLOOR -> isSolid(state);
            };
            if (hit) return y + 1;
        }
        return settings.minY();
    }

    private boolean isFluid(int state) {
        // 엔드의 기본 유체는 공기라 waterId 가 공기일 수 있다
        return !ChunkSection.isAir(state) && (state == waterId || state == lavaId);
    }

    private boolean isSolid(int state) {
        return !ChunkSection.isAir(state) && !isFluid(state);
    }

    private SpawnSearchResult findClimateSpawnPosition() {
        if (spawnTargets.isEmpty()) return new SpawnSearchResult(0, 0, Long.MAX_VALUE);
        SpawnSearchResult result = spawnFitness(0, 0);
        result = radialSearch(result, 2048.0f, 512.0f);
        return radialSearch(result, 512.0f, 32.0f);
    }

    private SpawnSearchResult radialSearch(SpawnSearchResult current, float maxDistance, float step) {
        float angle = 0.0f;
        float distance = step;
        int originX = current.x();
        int originZ = current.z();
        SpawnSearchResult best = current;

        while (distance <= maxDistance) {
            int x = originX + (int)(Math.sin(angle) * distance);
            int z = originZ + (int)(Math.cos(angle) * distance);
            SpawnSearchResult candidate = spawnFitness(x, z);
            if (candidate.fitness() < best.fitness()) best = candidate;

            angle += step / distance;
            if (angle > Math.PI * 2.0) {
                angle = 0.0f;
                distance += step;
            }
        }
        return best;
    }

    private SpawnSearchResult spawnFitness(int x, int z) {
        double distanceSquared = (double)x * (double)x + (double)z * (double)z;
        long distancePenalty = (long)(100_000_000.0 * Math.pow(distanceSquared / 6_250_000.0, 2.0));

        DensityFunction.SinglePointContext ctx =
            new DensityFunction.SinglePointContext((x >> 2) * 4, 0, (z >> 2) * 4);
        long[] target = {
            BiomeSampler.quantize((float) router.temperature().compute(ctx)),
            BiomeSampler.quantize((float) router.humidity().compute(ctx)),
            BiomeSampler.quantize((float) router.continents().compute(ctx)),
            BiomeSampler.quantize((float) router.erosion().compute(ctx)),
            0L,
            BiomeSampler.quantize((float) router.ridges().compute(ctx))
        };

        long best = Long.MAX_VALUE;
        for (SpawnTarget spawnTarget : spawnTargets) {
            best = Math.min(best, spawnTarget.fitness(target));
        }
        return new SpawnSearchResult(x, z, distancePenalty + best);
    }

    private static List<SpawnTarget> loadSpawnTargets(JsonObject noiseSettings) {
        JsonArray targets = noiseSettings.getAsJsonArray("spawn_target");
        List<SpawnTarget> result = new ArrayList<>(targets.size());
        for (JsonElement el : targets) {
            JsonObject obj = el.getAsJsonObject();
            result.add(new SpawnTarget(
                parameter(obj.get("temperature")),
                parameter(obj.get("humidity")),
                parameter(obj.get("continentalness")),
                parameter(obj.get("erosion")),
                parameter(obj.get("depth")),
                parameter(obj.get("weirdness")),
                BiomeSampler.quantize(obj.get("offset").getAsFloat())
            ));
        }
        return List.copyOf(result);
    }

    private static Parameter parameter(JsonElement element) {
        if (element.isJsonArray()) {
            JsonArray arr = element.getAsJsonArray();
            return new Parameter(BiomeSampler.quantize(arr.get(0).getAsFloat()),
                BiomeSampler.quantize(arr.get(1).getAsFloat()));
        }
        long point = BiomeSampler.quantize(element.getAsFloat());
        return new Parameter(point, point);
    }

    /** generate()가 이미 샘플한 biome id를 함께 돌려줘, 호출부가 같은 청크의 biome을 다시 샘플하지 않게 한다. */
    /** noiseChunk: 이 청크를 만든 NoiseChunk — 카버가 다시 쓴다(바닐라 getOrCreateNoiseChunk). 보간은 끝난 상태. */
    /** aquifer: 지형 채우기에 쓴 aquifer — 카버가 그대로 다시 쓴다(바닐라 noiseChunk.aquifer(); 캐시는 위치의 순수 함수). */
    public record Generated(ChunkColumn col, int[] biomeIds, NoiseChunk noiseChunk, Aquifer aquifer) {
        public Generated(ChunkColumn col, int[] biomeIds) { this(col, biomeIds, null, null); }
    }

    @Override
    public ChunkColumn generate(int chunkX, int chunkZ) {
        return generateWithBiomes(chunkX, chunkZ).col();
    }

    public Generated generateWithBiomes(int chunkX, int chunkZ) {
        return generateWithBiomes(chunkX, chunkZ, null);
    }

    /** 실제 월드 청크용: 주변 terrain_adaptation 구조물의 Beardifier 를 적용한 지형. 높이 질의용 generate() 는 바닐라처럼 beard 없음. */
    public Generated generateWorldChunk(int chunkX, int chunkZ) {
        // FlatLevelSource.fillFromNoise 는 Beardifier 를 쓰지 않는다
        if (flatLayers != null) return generateFlat(chunkX, chunkZ);
        return generateWithBiomes(chunkX, chunkZ, beardifierFor(chunkX, chunkZ));
    }

    // 시작점 캐시(Beardifier 전용 — 장식에 쓰지 않으므로 조각 상태가 바뀌지 않는다)
    private final Map<Long, List<org.domi.furnace.server.world.gen.structure.StructureStart>> beardStartCache =
        java.util.Collections.synchronizedMap(new java.util.LinkedHashMap<>(64, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, List<org.domi.furnace.server.world.gen.structure.StructureStart>> eldest) {
                return size() > 4096;
            }
        });

    /** Beardifier.forStructuresInChunk — 반경 8 청크 시작점 중 (확장된) 상자가 이 청크와 겹치는 terrain_adaptation 구조물. */
    public org.domi.furnace.server.world.gen.structure.Beardifier beardifierFor(int cx, int cz) {
        List<org.domi.furnace.server.world.gen.structure.StructureStart> refs = new ArrayList<>();
        int minX = cx * 16, minZ = cz * 16;
        // 옆 청크를 만드는 스레드와 훑는 칸이 거의 같다 — 남이 계산 중인 칸은 건너뛰어 나눠 계산하고, 다 돈 뒤에 그 칸들만 기다린다.
        List<List<org.domi.furnace.server.world.gen.structure.StructureStart>> around = new ArrayList<>(17 * 17);
        for (int i = 0; i < 17 * 17; i++) around.add(beardStarts(cx - 8 + i % 17, cz - 8 + i / 17, false));
        for (int i = 0; i < 17 * 17; i++) {
            List<org.domi.furnace.server.world.gen.structure.StructureStart> starts = around.get(i);
            if (starts == null) starts = beardStarts(cx - 8 + i % 17, cz - 8 + i / 17, true);
            for (var s : starts) {
                if ("none".equals(s.terrainAdaptation())) continue;
                var b = s.boundingBox();
                if (b.maxX() >= minX && b.minX() <= minX + 15 && b.maxZ() >= minZ && b.minZ() <= minZ + 15) refs.add(s);
            }
        }
        if (refs.isEmpty()) return null;
        return org.domi.furnace.server.world.gen.structure.Beardifier.forChunk(refs, cx, cz);
    }

    /** Beardifier 용 시작점. 다른 스레드가 그 청크를 계산하고 있으면 wait 일 때만 기다리고, 아니면 null. */
    private List<org.domi.furnace.server.world.gen.structure.StructureStart> beardStarts(int cx, int cz, boolean wait) {
        long key = chunkKey(cx, cz);
        List<org.domi.furnace.server.world.gen.structure.StructureStart> starts = beardStartCache.get(key);
        if (starts != null) return starts;
        return startsOnce(cx, cz, true, wait);
    }

    /** 월드젠 단계 훅을 건다(null 이면 뗀다). 이미 만든 청크·캐시는 그대로다 — 월드를 열 때 처음 청크를 만들기 전에 건다. */
    public void generationHooks(GenHooks hooks) {
        this.genHooks = hooks;
        refreshHookCaches();
    }

    /** 마지막으로 캐시를 채울 때의 훅 표식({@link GenHooks#stamp}, 0 = 훅 없음). 바뀌었으면(핫 리로드·훅 교체·꺼짐) 캐시가 낡았다. */
    private volatile long hookStamp;

    /**
     * 훅이 바뀌었으면 훅 결과가 든 캐시(지형·높이·구조물 시작점·pristine)를 비운다 — 새 청크·청크 재생성이 지금 훅으로 만들게.
     * 서버 경로 청크 생성과 재생성 앞에서 부른다(훅 없는 월드는 volatile 읽기 하나). 서버 경로의 공유 장식 저장소(이미 장식이 넘친
     * 청크, 만들고 있던 pristine)는 다시 만들 수 없어 그대로 둔다. 비우는 사이 돌던 생성이 옛 값을 다시 넣을 수 있다 — 캐시는 언제
     * 비워도 되는 것들이라 다음 바뀜까지 그 몇 칸만 옛 훅 결과다.
     */
    public void refreshHookCaches() {
        GenHooks h = genHooks;
        long now = h == null ? 0L : h.stamp();
        if (now == hookStamp) return;
        synchronized (this) {
            if (now == hookStamp) return;
            terrainCache.clear();
            surfaceHeightCache.clear();
            beardStartCache.clear();
            chunkBiomeCache.clear();
            sharedStarts.clear();
            pipeline.clearPristineCache();
            hookStamp = now;
        }
    }

    public GenHooks generationHooks() { return genHooks; }

    /**
     * 이 생성기를 쓰는 월드의 레벨 서비스(난이도·시간·레지스트리) — 구조물 몹 finalizeSpawn 이 바닐라 WorldGenRegion 처럼 그 서버 레벨의 값을 읽는다(T-221).
     * 월드에 걸리기 전(도구·시험)은 {@link org.domi.furnace.server.block.LevelServices#DEFAULT}.
     */
    private volatile java.util.function.Supplier<org.domi.furnace.server.block.LevelServices> levelServices =
            () -> org.domi.furnace.server.block.LevelServices.DEFAULT;

    /** 월드가 만들어질 때 건다(바탕을 바꾸면 AnvilWorldSource 가 옮긴다). */
    public void bindLevelServices(java.util.function.Supplier<org.domi.furnace.server.block.LevelServices> s) {
        this.levelServices = java.util.Objects.requireNonNull(s, "levelServices");
        if (featurePlacer != null) featurePlacer.setLevelServices(s);
    }

    public java.util.function.Supplier<org.domi.furnace.server.block.LevelServices> levelServicesBinding() { return levelServices; }

    /** 월드 장식 목록(T-217 World#addChunkDecorator). */
    private final ChunkDecorators chunkDecorators = new ChunkDecorators();

    @Override
    public ChunkDecorators chunkDecorators() { return chunkDecorators; }

    /**
     * 그 청크를 처음 만들 때 동물을 놓는가 — 바닐라 NoiseBasedChunkGenerator.spawnOriginalMobs(평지 FlatLevelSource 는 비어 있다).
     * 훅이 MOBS 를 끄면 놓지 않는다(Bukkit shouldGenerateMobs). 평지에서도 훅에 묻는다(Paper CustomChunkGenerator 가 늘 묻는다).
     */
    public boolean spawnsOriginalMobs(int chunkX, int chunkZ) {
        ReplacedGenerator o = override;
        if (o != null) {
            // 바뀐 생성기가 원래 생성기의 spawnOriginalMobs 를 부르면 놓는다(놓는 일은 부른 쪽이 바로 뒤에 한다 — 가정: 그 뒤에 다른 일을 하지 않는다)
            boolean[] ran = {false};
            o.spawnOriginalMobs(chunkX, chunkZ, () -> ran[0] = true);
            if (!ran[0]) return false;
        }
        GenHooks h = genHooks;
        boolean asked = h == null || h.vanilla(org.domi.furnace.api.worldgen.GenerationStage.MOBS, chunkX, chunkZ);
        return asked && !isFlat();
    }

    /** 동물을 놓는 단계의 레벨 난수(바닐라는 단계마다 WorldGenRegion 을 새로 만들어 같은 자리에서 다시 시작한다). 장식기가 없으면 null. */
    public org.domi.furnace.server.block.RandomSource spawnRandom(int chunkX, int chunkZ) {
        return featurePlacer == null ? null : org.domi.furnace.server.world.gen.structure.StructureMobs.randomOf(featurePlacer.regionRandom(chunkX, chunkZ));
    }

    private Generated generateWithBiomes(int chunkX, int chunkZ, org.domi.furnace.server.world.gen.structure.Beardifier beard) {
        if (flatLayers != null) return generateFlat(chunkX, chunkZ);
        ReplacedGenerator o = override;
        if (o != null) return generateOverridden(chunkX, chunkZ, beard, o);
        int minY      = settings.minY();       // -64
        int height    = settings.height();     // 384
        int seaLevel  = settings.seaLevel();   // 63
        int lavaFloor = settings.lavaFloorY(); // -54

        NoiseChunk nc = new NoiseChunk(chunkX, chunkZ, router, settings, reg);
        Aquifer aquifer = settings.aquifersEnabled()
            ? new NoiseBasedAquifer(nc, chunkX, chunkZ, router, settings, router.aquiferRandom(), stoneId, waterId, lavaId)
            : new DisabledAquifer(seaLevel, lavaFloor, waterId, lavaId);
        nc.setBeardifier(beard);
        GenHooks hooks = genHooks;
        boolean vanillaNoise = hooks == null || hooks.vanilla(org.domi.furnace.api.worldgen.GenerationStage.NOISE, chunkX, chunkZ);
        // 바닐라 노이즈를 끈 청크는 공기에서 시작한다(바이옴은 그대로 샘플한다)
        int[] blockIds = vanillaNoise ? nc.generateBlockIds(stoneId, aquifer) : new int[levelSections * 4096];

        ChunkColumn col = new ChunkColumn(0, reg.directBits(), biomeDirectBits, levelMinY, levelSections);
        if (blockIds.length != levelSections * 4096) {
            // 노이즈 높이가 차원 높이보다 낮다(네더 0..127 / 차원 0..255) — 나머지는 공기.
            int[] full = new int[levelSections * 4096];
            System.arraycopy(blockIds, 0, full, (minY - levelMinY) * 256, blockIds.length);
            blockIds = full;
        }

        int[] biomeIds = biomeSampler.sampleChunk(chunkX, chunkZ, nc);
        chunkBiomeCache.put(chunkKey(chunkX, chunkZ), biomeIds.clone());
        col.loadGenerated(blockIds, biomeIds);
        if (vanillaNoise) nc.transferFluidMarks(col);   // 대수층 경계 유체 — 청크가 붙을 때 유체 틱(A06-03)
        boolean biomesChanged = hooks != null && hooks.chunkStage(org.domi.furnace.api.worldgen.GenerationStage.NOISE, col, chunkX, chunkZ, biomeIds);

        if (hooks == null || hooks.vanilla(org.domi.furnace.api.worldgen.GenerationStage.SURFACE, chunkX, chunkZ)) {
            surfaceSystem.buildSurface(col, biomeIds, nc, chunkX, chunkZ);
        }
        if (hooks != null) biomesChanged |= hooks.chunkStage(org.domi.furnace.api.worldgen.GenerationStage.SURFACE, col, chunkX, chunkZ, biomeIds);
        if (biomesChanged) chunkBiomeCache.put(chunkKey(chunkX, chunkZ), biomeIds.clone());   // 훅이 바꾼 바이옴(T-217 setBiome)
        col.rebuildHeightmapsAfterSurface();
        col.clearDirty();

        return new Generated(col, biomeIds, nc, aquifer);
    }

    /** FlatLevelSource.fillFromNoise: 남은(null 이 아닌) 층을 차원 최저 높이부터 채운다. 표면 규칙·대수층 없음. */
    private Generated generateFlat(int chunkX, int chunkZ) {
        int[] blockIds = new int[levelSections * 4096];
        GenHooks hooks = genHooks;
        if (hooks == null || hooks.vanilla(org.domi.furnace.api.worldgen.GenerationStage.NOISE, chunkX, chunkZ)) {
            int[] filled = flatLayers.filled();
            for (int i = 0, n = Math.min(filled.length, levelSections * 16); i < n; i++) {
                if (filled[i] >= 0) java.util.Arrays.fill(blockIds, i * 256, i * 256 + 256, filled[i]);
            }
        }
        int[] biomeIds;
        if (biomeProvider != null) {
            biomeIds = biomeSampler.sampleChunk(chunkX, chunkZ, null);   // 공급자(기후 0) — 바닐라 fillBiomesFromNoise 순서
        } else {
            biomeIds = new int[levelSections * 64];
            java.util.Arrays.fill(biomeIds, flatBiomeId);
        }
        ChunkColumn col = new ChunkColumn(0, reg.directBits(), biomeDirectBits, levelMinY, levelSections);
        col.loadGenerated(blockIds, biomeIds);
        if (hooks != null) {
            hooks.chunkStage(org.domi.furnace.api.worldgen.GenerationStage.NOISE, col, chunkX, chunkZ, biomeIds);
            hooks.chunkStage(org.domi.furnace.api.worldgen.GenerationStage.SURFACE, col, chunkX, chunkZ, biomeIds);
        }
        col.rebuildHeightmapsAfterSurface();
        col.clearDirty();
        return new Generated(col, biomeIds);
    }

    /** 청크 biome id 배열에 등장하는 biome 이름 집합 — FeaturePlacer의 neighborBiomes 구성 단위(청크당 한 번만 계산해 재사용). */
    public Set<String> biomeNamesOf(int[] biomeIds) {
        boolean[] seen = new boolean[registryBiomeNames.length];
        HashSet<String> names = new HashSet<>();
        for (int biomeId : biomeIds) {
            if (biomeId >= 0 && biomeId < registryBiomeNames.length && !seen[biomeId]) {
                seen[biomeId] = true;
                names.add(registryBiomeNames[biomeId]);
            } else if (biomeId >= registryBiomeNames.length) {
                String late = lateBiomeName(biomeId);   // 서버 시작 뒤 넣은 바이옴(NMS 늦은 등록)
                if (!late.isEmpty()) names.add(late);
            }
        }
        return names;
    }

    private void applyCarvers(ChunkColumn col, int chunkX, int chunkZ, NoiseChunk nc) {
        applyCarvers(col, chunkX, chunkZ, nc, null, null);
    }

    /**
     * biomeIds 는 장식 단계가 읽을 그 청크의 바이옴 배열(생성 결과 {@link Generated#biomeIds()}) — 카버 훅의 setBiome 이 함께 바꾼다.
     * null 이면(장식이 뒤따르지 않는 길) 섹션만 바뀐다.
     */
    private void applyCarvers(ChunkColumn col, int chunkX, int chunkZ, NoiseChunk nc, Aquifer reuse, int[] biomeIds) {
        ReplacedGenerator o = override;
        if (o != null && flatLayers == null) {
            // 바뀐 생성기의 applyCarvers — 원래 생성기의 카버(+ Bukkit 카버 훅)는 nativeStep. 하이트맵 고정은 바닐라 단계 끝처럼 늘 한다.
            o.applyCarvers(new Stage(col, chunkX, chunkZ), () -> carveNative(col, chunkX, chunkZ, nc, reuse, biomeIds));
            col.freezeWgHeightmaps();
            return;
        }
        carveNative(col, chunkX, chunkZ, nc, reuse, biomeIds);
        col.freezeWgHeightmaps();
    }

    private void carveNative(ChunkColumn col, int chunkX, int chunkZ, NoiseChunk nc, Aquifer reuse, int[] biomeIds) {
        if (flatLayers != null) {
            // FlatLevelSource.applyCarvers 는 비어 있다
            carverHook(col, chunkX, chunkZ, biomeIds);
            return;
        }
        CarvingMask mask = new CarvingMask(settings.minY(), settings.genDepth());
        Aquifer aquifer = reuse != null ? reuse : settings.aquifersEnabled()
            ? new NoiseBasedAquifer(nc, chunkX, chunkZ, router, settings, router.aquiferRandom(), stoneId, waterId, lavaId)
            : new DisabledAquifer(settings.seaLevel(), settings.lavaFloorY(), waterId, lavaId);

        WorldgenRandom worldgenRandom = overworldCarvers.random();
        // carve regrass용 스냅샷 — vanilla WORLD_SURFACE_WG처럼 carve 이전(buildSurface 직후) 상태로 고정.
        int[] surfaceYGrid = surfaceSystem.surfaceYGrid(col);

        GenHooks hooks = genHooks;
        boolean vanillaCarvers = hooks == null || hooks.vanilla(org.domi.furnace.api.worldgen.GenerationStage.CARVERS, chunkX, chunkZ);
        for (int originX = chunkX - 8; vanillaCarvers && originX <= chunkX + 8; originX++) {
            for (int originZ = chunkZ - 8; originZ <= chunkZ + 8; originZ++) {
                org.domi.furnace.server.world.gen.carver.WorldCarver.ChunkPos originPos =
                    new org.domi.furnace.server.world.gen.carver.WorldCarver.ChunkPos(originX, originZ);
                int carverIndex = 0;
                List<OverworldCarvers.Entry> carvers = !overworldCarvers.perBiome() ? overworldCarvers.entries()
                    : overworldCarvers.entries(carverBiome(originX, originZ));
                for (OverworldCarvers.Entry entry : carvers) {
                    worldgenRandom.setLargeFeatureSeed(this.seed + carverIndex, originX, originZ);
                    if (entry.carver().isStartChunk(entry.config(), worldgenRandom)) {
                        entry.carver().carve(col, entry.config(), chunkX, chunkZ,
                            settings, aquifer, reg, mask, worldgenRandom, originPos,
                            surfaceSystem, nc, surfaceYGrid);
                    }
                    carverIndex++;
                }
            }
        }
        carverHook(col, chunkX, chunkZ, biomeIds);
    }

    // carverBiome 의 직접 사상 캐시 — 청크 하나가 둘레 289청크를 묻고 이웃 청크가 같은 답을 다시 묻는다. 칸: 사용 표시 1 · 바이옴 19 · cx 22 · cz 22비트.
    private final java.util.concurrent.atomic.AtomicLongArray carverBiomes = new java.util.concurrent.atomic.AtomicLongArray(CARVER_BIOME_SLOTS);
    private static final int CARVER_BIOME_SLOTS = 1 << 12;

    /** 바닐라 ChunkAccess.carverBiome: 그 청크의 카버 목록을 정하는 바이옴 — 청크 모서리(최소 x, y 0, 최소 z). */
    private int carverBiome(int cx, int cz) {
        long key = (long) (cx & 0x3FFFFF) << 22 | cz & 0x3FFFFF;
        int slot = (cx & 63) << 6 | cz & 63;
        long v = carverBiomes.get(slot);
        if (v < 0 && (v & 0xFFFFFFFFFFFL) == key) return (int) (v >>> 44) & 0x7FFFF;
        int id = biomeSampler.sampleQuart(cx << 2, 0, cz << 2, router);
        carverBiomes.set(slot, 1L << 63 | (long) id << 44 | key);
        return id;
    }

    private void carverHook(ChunkColumn col, int chunkX, int chunkZ, int[] biomeIds) {
        GenHooks hooks = genHooks;
        if (hooks != null && hooks.chunkStage(org.domi.furnace.api.worldgen.GenerationStage.CARVERS, col, chunkX, chunkZ, biomeIds)
                && biomeIds != null) {
            chunkBiomeCache.put(chunkKey(chunkX, chunkZ), biomeIds.clone());   // 훅이 바꾼 바이옴(표면 단계와 같게)
        }
    }

    public void applyCarvers(ChunkColumn col, int cx, int cz) {
        NoiseChunk nc = new NoiseChunk(cx, cz, router, settings, reg);
        applyCarvers(col, cx, cz, nc);
    }

    /** 생성 결과의 NoiseChunk 를 다시 써서 카버를 돌린다(새 NoiseChunk 를 만드는 비용 — 기후 캐시·DF 감싸기 — 을 아낀다). */
    public void applyCarvers(Generated g, int cx, int cz) {
        if (g.noiseChunk() != null) applyCarvers(g.col(), cx, cz, g.noiseChunk(), g.aquifer(), g.biomeIds());
        else applyCarvers(g.col(), cx, cz, new NoiseChunk(cx, cz, router, settings, reg), null, g.biomeIds());
    }

    /**
     * 어느 월드에도 속하지 않는 바닐라 청크 하나(Paper createVanillaChunkData 의 단계: 구조물 시작·바이옴·노이즈·표면·카버·장식을 가운데
     * 청크에만 돌리고 이웃은 평원 바이옴의 빈 청크). 플러그인 훅이 없는 {@link #freshCopy} 사본에서 부른다.
     */
    public ChunkColumn generateDetached(int cx, int cz) {
        var starts = applyStructureStarts(cx, cz);
        Generated g;
        if (flatLayers != null) {
            g = generateFlat(cx, cz);
        } else {
            var adapting = starts.stream().filter(s -> !"none".equals(s.terrainAdaptation())).toList();
            g = generateWithBiomes(cx, cz, adapting.isEmpty() ? null : org.domi.furnace.server.world.gen.structure.Beardifier.forChunk(adapting, cx, cz));
        }
        ChunkColumn col = g.col();
        NoiseChunk nc = g.noiseChunk() != null ? g.noiseChunk() : new NoiseChunk(cx, cz, router, settings, reg);
        if (flatLayers == null) applyCarvers(col, cx, cz, nc);
        if (featurePlacer != null) {
            int[] biomeIds = g.biomeIds();
            Set<String> biomes = new HashSet<>();
            biomes.add("minecraft:plains");
            for (int id : biomeIds) if (id >= 0 && id < registryBiomeNames.length) biomes.add(registryBiomeNames[id]);
            FeatureWorldView view = new FeatureWorldView(col, cx, cz, biomeIds, seed);
            view.skyLight(dimension == Dimension.OVERWORLD);
            featurePlacer.decorate(view, biomes, cx, cz, starts, null);
            col.compactSections();
            col.clearDirty();
        }
        return col;
    }

    /** 디버그: quart 좌표(월드 quart x, 월드 quart y=블록y/4, 월드 quart z)의 기후 타깃 6개(온도·습도·대륙성·침식·깊이·기이함). */
    public long[] climateTarget(int quartX, int quartY, int quartZ) {
        org.domi.furnace.server.world.gen.df.DensityFunction.SinglePointContext ctx =
            new org.domi.furnace.server.world.gen.df.DensityFunction.SinglePointContext(quartX * 4, quartY * 4, quartZ * 4);
        return new long[] {
            BiomeSampler.quantize((float) router.temperature().compute(ctx)),
            BiomeSampler.quantize((float) router.humidity().compute(ctx)),
            BiomeSampler.quantize((float) router.continents().compute(ctx)),
            BiomeSampler.quantize((float) router.erosion().compute(ctx)),
            BiomeSampler.quantize((float) router.depth().compute(ctx)),
            BiomeSampler.quantize((float) router.ridges().compute(ctx))
        };
    }

    /** 플러그인 읽기용(World#noiseSample): 기후 6값(바이옴 판정과 같은 4칸 격자)과 그 칸의 final_density. 순수 계산이라 아무 스레드. */
    public double[] noiseSample(int x, int y, int z) {
        var quart = new org.domi.furnace.server.world.gen.df.DensityFunction.SinglePointContext((x >> 2) * 4, (y >> 2) * 4, (z >> 2) * 4);
        var cell = new org.domi.furnace.server.world.gen.df.DensityFunction.SinglePointContext(x, y, z);
        return new double[] {
            router.temperature().compute(quart), router.humidity().compute(quart), router.continents().compute(quart),
            router.erosion().compute(quart), router.depth().compute(quart), router.ridges().compute(quart),
            router.finalDensity().compute(cell)
        };
    }

    public int[] sampleBiomes(int cx, int cz) {
        ReplacedGenerator o = override;
        if (o != null) return overrideChunkBiomes(o, cx, cz);
        NoiseChunk nc = new NoiseChunk(cx, cz, router, settings, reg);
        return biomeSampler.sampleChunk(cx, cz, nc);
    }

    public ChunkColumn generateWithCarvers(int chunkX, int chunkZ) {
        ChunkColumn col = generate(chunkX, chunkZ);
        NoiseChunk nc = new NoiseChunk(chunkX, chunkZ, router, settings, reg);
        applyCarvers(col, chunkX, chunkZ, nc);
        return col;
    }

    /**
     * M4g-e S2a — placement 판정된 청크에서 지원 구조물(현재 desert_pyramid)의 StructureStart 를 생성한다.
     * 블록은 쓰지 않는다(S2b 이후). 높이 조회는 매 호출마다 해당 청크를 SURFACE 상태로 재생성해 조회한다(캐시는 S3+).
     */
    public List<org.domi.furnace.server.world.gen.structure.StructureStart> applyStructureStarts(int cx, int cz) {
        GenHooks hooks = genHooks;
        // 바뀐 생성기는 바닐라 ChunkGenerator.createStructures 를 물려받는다 — Bukkit 구조물 훅(CustomChunkGenerator)을 거치지 않는다
        if (hooks == null || override != null) return accepted(structureEngine.createStarts(cx, cz, this));
        if (!hooks.vanilla(org.domi.furnace.api.worldgen.GenerationStage.STRUCTURES, cx, cz)) return new ArrayList<>();
        List<org.domi.furnace.server.world.gen.structure.StructureStart> starts = structureEngine.createStarts(cx, cz, this);
        starts.removeIf(st -> !hooks.structure(st.structureId(), cx, cz));
        return accepted(starts);
    }

    /** 플러그인이 거절한 시작점을 뺀다(StructureStartEvent). */
    private List<org.domi.furnace.server.world.gen.structure.StructureStart> accepted(List<org.domi.furnace.server.world.gen.structure.StructureStart> starts) {
        structureEngine.dropRefused(starts);
        return starts;
    }

    // 공유해도 되는 시작점 결과 캐시 — 위치만의 함수라 결과가 바뀌지 않는다.
    // 빈 결과(대부분의 청크)와 jigsaw 조각만으로 된 결과(마을·고대 도시 등 — 배치 중 조각 상태가 바뀌지 않고 afterPlace 도 없다)만 넣는다.
    // 다른 구조물(요새·폐광·사막 신전 …)은 장식 중 조각 상태(높이 등)가 바뀌므로 매번 새로 만든다.
    private final java.util.concurrent.ConcurrentHashMap<Long, List<org.domi.furnace.server.world.gen.structure.StructureStart>> sharedStarts =
        new java.util.concurrent.ConcurrentHashMap<>();
    private static final int SHARED_START_CACHE_LIMIT = 1 << 18;

    /** 공유 캐시에 결과가 있으면 그것(없으면 null). */
    public List<org.domi.furnace.server.world.gen.structure.StructureStart> cachedStructureStarts(int cx, int cz) {
        return sharedStarts.get(chunkKey(cx, cz));
    }

    /** 이미 시작점이 없다고 알려진 청크인가. */
    public boolean knownNoStructureStarts(int cx, int cz) {
        List<org.domi.furnace.server.world.gen.structure.StructureStart> l = sharedStarts.get(chunkKey(cx, cz));
        return l != null && l.isEmpty();
    }

    /** {@link #applyStructureStarts} 와 같은 결과 — 공유해도 되는 결과는 기억해 다음 호출을 건너뛴다. */
    public List<org.domi.furnace.server.world.gen.structure.StructureStart> structureStartsFresh(int cx, int cz) {
        long key = chunkKey(cx, cz);
        List<org.domi.furnace.server.world.gen.structure.StructureStart> cached = sharedStarts.get(key);
        return cached != null ? cached : startsOnce(cx, cz, false, true);
    }

    /** 지금 시작점을 계산하는 청크들. 여러 스레드가 같은 청크를 겹쳐 계산하지 않게 한다. */
    private final java.util.concurrent.ConcurrentHashMap<Long, java.util.concurrent.CompletableFuture<Void>> startsInFlight =
        new java.util.concurrent.ConcurrentHashMap<>();
    /** 이 스레드가 시작점을 계산하는 중인가 — 그 안에서 또 물으면 기다리지 않고 직접 계산한다(서로 기다려 멈추지 않게). */
    private static final ThreadLocal<Boolean> COMPUTING_STARTS = ThreadLocal.withInitial(() -> false);

    /**
     * 시작점을 계산한다. 다른 스레드가 같은 청크를 계산하고 있으면 끝나기를 기다려 그 결과를 쓴다(wait 가 거짓이면 null). 기다린 결과가 나눠 쓸 수 없는 것이면
     * ({@link #shareable}) 자기 것을 새로 만든다. beard 면 결과를 {@link #beardStartCache} 에 넣고, 거기 있는 것을 써도 된다.
     * 플러그인 코드가 끼는 월드(훅·바뀐 생성기·구조물 이벤트)는 그 코드가 무엇을 기다릴지 몰라 예전처럼 각자 계산한다.
     */
    private List<org.domi.furnace.server.world.gen.structure.StructureStart> startsOnce(int cx, int cz, boolean beard, boolean wait) {
        if (genHooks != null || override != null || structureEngine.askingStarts() || COMPUTING_STARTS.get()) return computeStarts(cx, cz, beard);
        long key = chunkKey(cx, cz);
        var mine = new java.util.concurrent.CompletableFuture<Void>();
        var other = startsInFlight.putIfAbsent(key, mine);
        if (other != null) {
            if (!wait) return null;
            other.join();
            var done = knownStarts(key, beard);
            return done != null ? done : computeStarts(cx, cz, beard);
        }
        COMPUTING_STARTS.set(true);
        try {
            var done = knownStarts(key, beard);   // 표를 본 뒤 여기 오기 전에 끝난 계산
            return done != null ? done : computeStarts(cx, cz, beard);
        } finally {
            COMPUTING_STARTS.set(false);
            startsInFlight.remove(key, mine);
            mine.complete(null);   // 실패해도 푼다 — 기다리던 쪽이 직접 계산하고 같은 예외를 만난다
        }
    }

    private List<org.domi.furnace.server.world.gen.structure.StructureStart> knownStarts(long key, boolean beard) {
        var shared = sharedStarts.get(key);
        return shared != null || !beard ? shared : beardStartCache.get(key);
    }

    private List<org.domi.furnace.server.world.gen.structure.StructureStart> computeStarts(int cx, int cz, boolean beard) {
        long key = chunkKey(cx, cz);
        List<org.domi.furnace.server.world.gen.structure.StructureStart> starts = applyStructureStarts(cx, cz);
        if (shareable(starts)) {
            if (sharedStarts.size() >= SHARED_START_CACHE_LIMIT) sharedStarts.clear();
            starts = List.copyOf(starts);
            sharedStarts.put(key, starts);
        }
        if (beard) beardStartCache.put(key, starts);
        return starts;
    }

    private static boolean shareable(List<org.domi.furnace.server.world.gen.structure.StructureStart> starts) {
        for (var s : starts) {
            for (var piece : s.pieces()) {
                if (!(piece instanceof org.domi.furnace.server.world.gen.structure.JigsawPiece)) return false;
            }
        }
        return true;
    }

    private volatile org.domi.furnace.server.world.gen.structure.StructureLocator locator;

    /** 구조물 찾기(/locate structure, 탐험 지도) — 생성과 같은 배치·선택으로 판정한다. */
    public org.domi.furnace.server.world.gen.structure.StructureLocator structureLocator() {
        var l = locator;
        if (l == null) locator = l = new org.domi.furnace.server.world.gen.structure.StructureLocator(structureEngine(), this);
        return l;
    }

    /** 월드 생성기에서 노이즈 생성기(디스크 래퍼면 그 안쪽). 없으면 null. */
    public static NoiseWorldSource of(WorldSource s) {
        if (s instanceof AnvilWorldSource a) s = a.base();
        if (s instanceof ScratchWorldSource t) s = t.base();
        return s instanceof NoiseWorldSource n ? n : null;
    }

    /** furnace.yml seeds.features 를 장식에 적용한다(새로 만드는 청크부터). */
    public void featureSeeds(String text) {
        if (featurePlacer != null) featurePlacer.featureSeeds(text);
    }

    /** 장식에 쓰고 있는 씨앗(configured feature 이름 → 씨앗). 없으면 빈 표. */
    public java.util.Map<String, Long> featureSeeds() { return featurePlacer == null ? java.util.Map.of() : featurePlacer.featureSeeds(); }

    public org.domi.furnace.server.world.gen.structure.StructureEngine structureEngine() {
        return structureEngine;
    }

    // ---- TerrainAccess ----
    @Override public int seaLevel() { return flatLayers != null ? FLAT_SEA_LEVEL : settings.seaLevel(); }

    @Override public int minY() { return flatLayers != null ? FLAT_MIN_Y : settings.ownMinY(); }

    @Override public int genDepth() { return flatLayers != null ? FLAT_GEN_DEPTH : settings.ownHeight(); }

    @Override
    public int firstOccupiedHeight(int heightmap, int blockX, int blockZ) {
        ReplacedGenerator o = override;
        if (o != null) {
            OptionalInt r = o.baseHeight(heightmap, blockX, blockZ);
            if (r.isPresent()) return r.getAsInt() - 1;
        }
        return nativeFirstOccupiedHeight(heightmap, blockX, blockZ);
    }

    /** 원래 생성기의 getBaseHeight - 1(바뀐 생성기 무시). */
    public int nativeFirstOccupiedHeight(int heightmap, int blockX, int blockZ) {
        // 플러그인 baseHeight 훅(Paper CustomChunkGenerator.getBaseHeight) — 정하지 않으면 바닐라. 훅 값은 첫 빈 칸 y 라 하나 뺀다.
        GenHooks hooks = genHooks;
        if (hooks != null) {
            var r = hooks.baseHeight(heightmap == HM_OCEAN_FLOOR_WG ? org.domi.furnace.api.worldgen.GenerationHeightmap.OCEAN_FLOOR_WG
                : org.domi.furnace.api.worldgen.GenerationHeightmap.WORLD_SURFACE_WG, blockX, blockZ);
            if (r.isPresent()) return r.getAsInt() - 1;
        }
        if (flatLayers != null) return flatBaseHeight(heightmap) - 1;
        return heightmap == HM_OCEAN_FLOOR_WG ? oceanFloorWgHeightAt(blockX, blockZ) : worldSurfaceHeightAt(blockX, blockZ);
    }

    /**
     * FlatLevelSource.getBaseHeight: 남은(null 이 아닌) 층을 위에서부터 보며 그 heightmap 술어(WORLD_SURFACE_WG 공기 아님,
     * OCEAN_FLOOR_WG blocksMotion)에 맞는 첫 층 바로 위. 없으면 차원 최저 높이. 열마다 같다.
     * 바닐라는 층 번호 상한을 높이(384)가 아니라 getMaxBuildHeight(320)로 잡는다 — 그대로 따른다.
     */
    private int flatBaseHeight(int heightmap) {
        int[] filled = flatLayers.filled();
        int top = Math.min(filled.length, levelMinY + levelSections * 16);
        for (int i = top - 1; i >= 0; i--) {
            int st = filled[i];
            if (st < 0) continue;
            boolean hit = heightmap == HM_OCEAN_FLOOR_WG ? org.domi.furnace.server.world.BlockAttrs.get().blocksMotion(st) : !ChunkSection.isAir(st);
            if (hit) return levelMinY + i + 1;
        }
        return levelMinY;
    }

    @Override
    public int baseBlock(int blockX, int blockY, int blockZ) {
        ReplacedGenerator o = override;
        if (o != null) {
            int[] column = overrideColumn(o, blockX, blockZ);
            if (column != null) {
                int i = blockY - settings.minY();
                return i >= 0 && i < column.length ? column[i] : ChunkSection.AIR;
            }
        }
        return nativeBaseBlock(blockX, blockY, blockZ);
    }

    /** 원래 생성기의 getBaseColumn 칸(바뀐 생성기 무시). */
    public int nativeBaseBlock(int blockX, int blockY, int blockZ) {
        if (flatLayers != null) {
            // FlatLevelSource.getBaseColumn: 층(null 은 공기), 그 위는 공기
            int i = blockY - levelMinY;
            int[] filled = flatLayers.filled();
            return i >= 0 && i < filled.length && i < levelSections * 16 && filled[i] >= 0 ? filled[i] : ChunkSection.AIR;
        }
        // 바닐라 NoiseBasedChunkGenerator.getBaseColumn = iterateNoiseColumn: 노이즈·대수층·광맥만, 표면 규칙 없음(높이 질의와 같다).
        // 예전에는 표면 규칙까지 한 청크를 만들어 읽었다 — 네더 화석은 청크마다 이웃 청크 표면을 몇 번씩 새로 만들었고(네더 생성 CPU 의
        // 큰 몫), 오버월드는 표면 규칙이 공기·물에 놓는 블록(빙산·악지 기둥)을 바닥으로 보았다.
        // 높이 질의와 같이 플러그인 NOISE·SURFACE 훅은 보지 않는다(ChunkGenerationHooks 규칙).
        int i = blockY - levelMinY;
        if (i < 0 || i >= levelSections * 16) return ChunkSection.AIR;
        int cx = Math.floorDiv(blockX, 16);
        int cz = Math.floorDiv(blockZ, 16);
        long key = chunkKey(cx, cz);
        // synchronizedMap.computeIfAbsent 는 생성 동안 맵 전체를 잠근다 — 락 밖에서 계산한다(순수 함수라 중복 계산도 같은 값).
        int[] ids = terrainCache.get(key);
        if (ids == null) {
            int[] fresh = noiseBlockIds(cx, cz);
            ids = terrainCache.putIfAbsent(key, fresh);
            if (ids == null) ids = fresh;
        }
        return ids[i * 256 + (blockZ - cz * 16) * 16 + (blockX - cx * 16)];
    }

    @Override
    public boolean coldEnoughToSnow(String biome, int x, int y, int z) {
        return BiomeClimate.coldEnoughToSnow(worldgenData.biomeTemperature(biome), worldgenData.biomeFrozenModifier(biome), x, y, z);
    }

    @Override
    public String biomeAt(int blockX, int blockY, int blockZ) {
        return biomeNameAt(blockX, blockY, blockZ);
    }

    /**
     * vanilla getFirstOccupiedHeight(WORLD_SURFACE_WG) 근사 — 대상 청크를 SURFACE 상태로 생성해 최상단 비-공기 y 조회.
     * 청크당 결과를 {@link #surfaceHeightCache}에 메모이제이션해 동일 청크 반복 조회 시 재생성(42ms 실측)을 제거한다.
     */
    int worldSurfaceHeightAt(int blockX, int blockZ) {
        int cx = Math.floorDiv(blockX, 16);
        int cz = Math.floorDiv(blockZ, 16);
        int[] heights = surfaceHeightsFor(cx, cz);
        int lx = blockX - cx * 16;
        int lz = blockZ - cz * 16;
        return heights[lz * 16 + lx];
    }

    /** OCEAN_FLOOR_WG 상당 getFirstOccupiedHeight — 같은 청크 캐시의 뒤쪽 256칸. */
    int oceanFloorWgHeightAt(int blockX, int blockZ) {
        int cx = Math.floorDiv(blockX, 16);
        int cz = Math.floorDiv(blockZ, 16);
        int[] heights = surfaceHeightsFor(cx, cz);
        return heights[256 + (blockZ - cz * 16) * 16 + (blockX - cx * 16)];
    }

    /** 높이 캐시 조회 — 계산은 락 밖에서 한다(순수 함수라 두 스레드가 동시에 계산해도 같은 값, 먼저 넣은 쪽을 쓴다). */
    private int[] surfaceHeightsFor(int cx, int cz) {
        long key = chunkKey(cx, cz);
        int[] heights = surfaceHeightCache.get(key);
        if (heights != null) return heights;
        int[] fresh = computeSurfaceHeights(cx, cz);
        heights = surfaceHeightCache.putIfAbsent(key, fresh);
        return heights != null ? heights : fresh;
    }

    /**
     * 구조물 배치용 높이(바닐라 getBaseHeight = iterateNoiseColumn: 노이즈·대수층·광맥만, 표면 규칙 없음).
     * 예전에는 표면 규칙·바이옴까지 다 한 청크를 만들어 높이를 읽었다 — 노이즈 블록만으로 충분하고 더 바닐라와 같다.
     */
    private int[] computeSurfaceHeights(int cx, int cz) {
        int[] ids = noiseBlockIds(cx, cz);
        int[] heights = new int[512];
        int minY = settings.minY(), maxY = settings.minY() + settings.height() - 1;
        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                int column = lz * 16 + lx;
                int ws = levelMinY, of = levelMinY;   // 채운 것이 없는 기둥: getBaseHeight 는 월드 최저 높이
                boolean top = false;
                for (int y = maxY; y >= minY; y--) {
                    int state = ids[(y - levelMinY) * 256 + column];
                    if (!top && !ChunkSection.isAir(state)) {
                        ws = y + 1;
                        top = true;
                    }
                    if (isSolid(state)) { of = y + 1; break; }
                }
                heights[column] = ws - 1;
                heights[256 + column] = of - 1;
            }
        }
        return heights;
    }

    /** 노이즈 단계 블록만(대수층·광맥 포함, beard·표면·바이옴 없음) — 차원 높이 배열(섹션 순, y·z·x). */
    private int[] noiseBlockIds(int chunkX, int chunkZ) {
        int minY = settings.minY();
        int seaLevel = settings.seaLevel();
        int lavaFloor = settings.lavaFloorY();
        NoiseChunk nc = new NoiseChunk(chunkX, chunkZ, router, settings, reg);
        Aquifer aquifer = settings.aquifersEnabled()
            ? new NoiseBasedAquifer(nc, chunkX, chunkZ, router, settings, router.aquiferRandom(), stoneId, waterId, lavaId)
            : new DisabledAquifer(seaLevel, lavaFloor, waterId, lavaId);
        int[] blockIds = nc.generateBlockIds(stoneId, aquifer);
        if (blockIds.length != levelSections * 4096) {
            int[] full = new int[levelSections * 4096];
            System.arraycopy(blockIds, 0, full, (minY - levelMinY) * 256, blockIds.length);
            blockIds = full;
        }
        return blockIds;
    }

    private static long chunkKey(int cx, int cz) {
        return (((long) cx) << 32) ^ (cz & 0xFFFFFFFFL);
    }

    /** 테스트 전용 — surfaceHeightCache에 실제로 캐시된(재생성이 아닌) 청크 수. */
    int surfaceHeightCacheSize() {
        return surfaceHeightCache.size();
    }

    /** 테스트 전용 — 캐시 전/후 실측 비교를 위해 캐시 맵 자체를 노출. */
    Map<Long, int[]> surfaceHeightCache() {
        return surfaceHeightCache;
    }

    /** 표면 규칙 실행기(시험·측정용). */
    public SurfaceSystem surfaceSystem() { return surfaceSystem; }

    /** BiomeSource.getNoiseBiome(quart 좌표, climate sampler) 의 레지스트리 id(/locate biome). */
    public int noiseBiomeIdAtQuart(int qx, int qy, int qz) {
        ReplacedGenerator o = override;
        if (o != null) return overrideBiomeId(o, qx, qy, qz);
        return biomeSampler.sampleQuart(qx, qy, qz, router);
    }

    @Override
    public int noiseBiome(int qx, int qy, int qz) {
        return flatLayers != null && biomeProvider == null ? flatBiomeId : noiseBiomeIdAtQuart(qx, qy, qz);
    }

    /** 바이옴 원천이 FixedBiomeSource 인 평지(공급자 없는 평지) — 모든 칸이 {@link #flatBiomeId()}. */
    public boolean flatFixedBiome() { return flatLayers != null && biomeProvider == null; }

    /** 레지스트리 id → 바이옴 이름(모르면 ""). */
    public String biomeName(int id) {
        if (id >= 0 && id < registryBiomeNames.length) return registryBiomeNames[id];
        return lateBiomeName(id);
    }

    /** BiomeSource.possibleBiomes 의 레지스트리 id(생성기를 바꿔 끼웠으면 그 생성기의 바이옴). */
    public java.util.Set<Integer> possibleBiomeIds() {
        ReplacedGenerator o = override;
        if (o == null) return biomeSampler.possibleBiomeIds();
        java.util.Set<Integer> ids = new java.util.HashSet<>();
        for (String name : o.possibleBiomes()) ids.add(overrideBiomeId(name));
        return ids;
    }

    /** vanilla getNoiseBiome(quart 좌표) — 구조물 validBiome 판정용. */
    private String biomeNameAt(int blockX, int blockY, int blockZ) {
        int qx = Math.floorDiv(blockX, 4);
        int qy = Math.floorDiv(blockY, 4);
        int qz = Math.floorDiv(blockZ, 4);
        ReplacedGenerator o = override;
        if (o != null) return o.noiseBiome(qx, qy, qz);
        return nativeBiomeNameAtQuart(qx, qy, qz);
    }

    /** 원래 생성기 바이옴 원천의 quart 바이옴 이름. */
    public String nativeBiomeNameAtQuart(int qx, int qy, int qz) {
        int id = biomeSampler.sampleQuart(qx, qy, qz, router);
        return (id >= 0 && id < registryBiomeNames.length) ? registryBiomeNames[id] : "";
    }

    public List<StructureSetPlacement> structurePlacementCandidates(int chunkX, int chunkZ) {
        return structurePlacementCatalog.placementsForChunk(seed, chunkX, chunkZ);
    }

    public org.domi.furnace.server.world.gen.pipeline.ChunkPipeline pipeline() { return pipeline; }

    /** 서버 경로 — 공유 월드 장식(바닐라처럼 청크마다 장식 한 번). */
    public ChunkColumn generateWithFeatures(int chunkX, int chunkZ) {
        refreshHookCaches();
        return pipeline.generateShared(chunkX, chunkZ).join();
    }

    /** 대조 도구용 — 청크 하나를 주변 3×3 장식까지 독립적으로 만든다(공유 상태 없음, 순정 featurespill 픽스처와 같은 의미). */
    public ChunkColumn generateIsolated(int chunkX, int chunkZ) {
        refreshHookCaches();
        return pipeline.generateFull(chunkX, chunkZ).join();
    }

    public void decorateCenter(ChunkColumn col, int cx, int cz) {
        if (featurePlacer == null) return;

        NoiseChunk nc = new NoiseChunk(cx, cz, router, settings, reg);
        int[] biomeIds = biomeSampler.sampleChunk(cx, cz, nc);
        FeatureWorldView view = new FeatureWorldView(col, cx, cz, biomeIds, seed);
        featurePlacer.decorate(view, collectNeighborBiomes(cx, cz), cx, cz);
        col.compactSections();
        col.clearDirty();
    }

    public void decorateOrigin(FeatureWorldView view, Set<String> neighborBiomes, int ox, int oz,
                                List<org.domi.furnace.server.world.gen.structure.StructureStart> starts) {
        ReplacedGenerator o = override;
        if (o == null) {
            decorateNative(view, neighborBiomes, ox, oz, starts);
            return;
        }
        // 원래 생성기의 applyBiomeDecoration 은 청크 바이옴을 자기 바이옴 원천이 낼 수 있는 것으로 거른다(바닐라 retainAll(possibleBiomes)) —
        // 바뀐 생성기의 바이옴(Terra 의 늦은 바이옴)은 걸러져 바닐라 지형지물이 없다. 구조물 조각·populator 는 그대로.
        Set<String> kept = new HashSet<>(neighborBiomes);
        kept.retainAll(nativePossibleBiomeNames());
        o.applyBiomeDecoration(ox, oz, () -> decorateNative(view, kept, ox, oz, starts));
    }

    private void decorateNative(FeatureWorldView view, Set<String> neighborBiomes, int ox, int oz,
                                List<org.domi.furnace.server.world.gen.structure.StructureStart> starts) {
        view.skyLight(dimension == Dimension.OVERWORLD);
        GenHooks hooks = genHooks;
        if (featurePlacer != null) featurePlacer.decorate(view, neighborBiomes, ox, oz, starts, hooks);
        if (hooks != null) hooks.decorate(view, ox, oz, GenHooks.decorationSeed(seed, ox, oz));
        chunkDecorators.run(view, ox, oz);   // 월드 장식(Bukkit BlockPopulator) — 바닐라 장식을 끈 청크도(CraftBukkit applyBiomeDecoration)
    }

    public FeaturePlacer featurePlacer() {
        return featurePlacer;
    }

    public long seed() {
        return seed;
    }

    public Set<String> collectNeighborBiomes(int chunkX, int chunkZ) {
        HashSet<String> result = new HashSet<>();
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int nx = chunkX + dx;
                int nz = chunkZ + dz;
                NoiseChunk noiseChunk = new NoiseChunk(nx, nz, router, settings, reg);
                int[] biomeIds = biomeSampler.sampleChunk(nx, nz, noiseChunk);
                for (int biomeId : biomeIds) {
                    if (biomeId >= 0 && biomeId < registryBiomeNames.length) {
                        result.add(registryBiomeNames[biomeId]);
                    }
                }
            }
        }
        return result;
    }

    // ───────────────────────── 생성기 덮어쓰기(GeneratorInternals, 12-16 Terra) ─────────────────────────

    /** 바꿔 끼운 생성기(바닐라 ChunkMap.worldGenContext 의 생성기). 없으면 null. */
    private volatile ReplacedGenerator override;

    /**
     * 생성기를 바꾼다(null 이면 원래대로). 생성 결과가 든 캐시를 비운다 — 월드를 연 직후, 첫 청크를 만들기 전에 부른다.
     * 구조물 동심원 위치는 원래 생성기로 남는다(바닐라: 레벨이 만들 때 정한 ChunkGeneratorStructureState).
     */
    public void generatorOverride(ReplacedGenerator o) {
        if (o != null && flatLayers != null) throw new IllegalStateException("a flat world cannot take a replaced chunk generator");
        synchronized (this) {
            this.override = o;
            defaultSpawn = null;   // 처음 스폰은 바뀐 생성기의 청크로 찾는다(바닐라 setInitialSpawn 은 WorldInitEvent 뒤)
            surfaceHeightCache.clear();
            terrainCache.clear();
            overrideColumns.clear();
            chunkBiomeCache.clear();
            beardStartCache.clear();
            sharedStarts.clear();
            pipeline.clearPristineCache();
        }
    }

    public ReplacedGenerator generatorOverride() { return override; }

    private static final String BIOME_REGISTRY = "minecraft:worldgen/biome";
    private final java.util.concurrent.ConcurrentHashMap<String, Integer> overrideBiomeIds = new java.util.concurrent.ConcurrentHashMap<>();

    /** 바뀐 생성기의 quart 바이옴의 레지스트리 번호(늦게 넣은 바이옴 포함). 레지스트리에 없는 이름이면 바닐라처럼 실패. */
    private int overrideBiomeId(ReplacedGenerator o, int qx, int qy, int qz) { return overrideBiomeId(o.noiseBiome(qx, qy, qz)); }

    private int overrideBiomeId(String name) {
        Integer id = name == null ? null : overrideBiomeIds.get(name);
        if (id != null) return id;
        int i = name == null ? -1 : org.domi.furnace.server.net.registry.RegistrySet.current().indexOf(BIOME_REGISTRY, name);
        if (i < 0) throw new IllegalStateException("the replaced chunk generator returned a biome that is not registered: " + name);
        overrideBiomeIds.put(name, i);
        return i;
    }

    /** 바닐라 ChunkAccess.fillBiomesFromNoise 순서(구역 아래→위, 구역 안 x·y·z)로 채운 청크 바이옴 배열(저장 순서 y·z·x). */
    private int[] overrideChunkBiomes(ReplacedGenerator o, int cx, int cz) {
        int dq0 = levelMinY >> 2, n = levelSections * 4;
        int[] out = new int[n * 16];
        for (int sec = 0; sec < levelSections; sec++) {
            for (int x = 0; x < 4; x++) {
                for (int y = 0; y < 4; y++) {
                    for (int z = 0; z < 4; z++) {
                        int qy = sec * 4 + y;
                        out[(qy * 4 + z) * 4 + x] = overrideBiomeId(o, cx * 4 + x, dq0 + qy, cz * 4 + z);
                    }
                }
            }
        }
        return out;
    }

    /** 늦게 넣은 바이옴의 이름(레지스트리 스냅숏 밖 번호). 모르면 "". */
    private static String lateBiomeName(int id) {
        if (id < 0) return "";
        List<String> live = org.domi.furnace.server.net.registry.RegistrySet.current().entries(BIOME_REGISTRY);
        return id < live.size() ? live.get(id) : "";
    }

    private volatile Set<String> nativePossibleNames;

    /** 원래 생성기의 바이옴 원천이 낼 수 있는 바이옴 이름. */
    public Set<String> nativePossibleBiomeNames() {
        Set<String> s = nativePossibleNames;
        if (s == null) {
            Set<String> out = new HashSet<>();
            for (int id : biomeSampler.possibleBiomeIds()) out.add(biomeName(id));
            nativePossibleNames = s = java.util.Set.copyOf(out);
        }
        return s;
    }

    /** 바뀐 생성기의 getBaseColumn(구조물이 같은 기둥을 여러 번 읽는다 — 기둥마다 한 번). */
    private final Map<Long, int[]> overrideColumns = java.util.Collections.synchronizedMap(
        new java.util.LinkedHashMap<>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, int[]> eldest) {
                return size() > 4096;
            }
        });

    private int[] overrideColumn(ReplacedGenerator o, int x, int z) {
        long key = chunkKey(x, z);
        int[] c = overrideColumns.get(key);
        if (c != null) return c.length == 0 ? null : c;
        c = o.baseColumn(x, z);
        overrideColumns.put(key, c == null ? new int[0] : c);
        return c;
    }

    /** 원래 생성기만 보는 지형 질의(구조물 동심원 위치 — 레벨이 만들 때 정한 생성기 상태). */
    private org.domi.furnace.server.world.gen.structure.TerrainAccess nativeTerrain() {
        NoiseWorldSource self = this;
        return new org.domi.furnace.server.world.gen.structure.TerrainAccess() {
            @Override public int seaLevel() { return self.seaLevel(); }
            @Override public int minY() { return self.minY(); }
            @Override public int genDepth() { return self.genDepth(); }
            @Override public int firstOccupiedHeight(int heightmap, int x, int z) { return self.nativeFirstOccupiedHeight(heightmap, x, z); }
            @Override public int baseBlock(int x, int y, int z) { return self.nativeBaseBlock(x, y, z); }
            @Override public boolean coldEnoughToSnow(String biome, int x, int y, int z) { return self.coldEnoughToSnow(biome, x, y, z); }
            @Override public String biomeAt(int x, int y, int z) {
                return self.nativeBiomeNameAtQuart(Math.floorDiv(x, 4), Math.floorDiv(y, 4), Math.floorDiv(z, 4));
            }
            @Override public int levelMinY() { return self.levelMinY(); }
            @Override public int levelMaxY() { return self.levelMaxY(); }
            @Override public String fixedBiome() { return self.fixedBiome(); }
        };
    }

    /** 바뀐 생성기에 건네는 만드는 중인 청크. */
    private final class Stage implements ReplacedGenerator.StageChunk {
        private final ChunkColumn col;
        private final int cx, cz;
        /** nativeStep 앞에 플러그인이 쓴 적이 있다(원래 노이즈는 공기 아닌 칸만 덮어쓴다). */
        boolean written;

        Stage(ChunkColumn col, int cx, int cz) { this.col = col; this.cx = cx; this.cz = cz; }

        @Override public int chunkX() { return cx; }
        @Override public int chunkZ() { return cz; }
        @Override public int minY() { return levelMinY; }
        @Override public int height() { return levelSections * 16; }

        private boolean inside(int x, int y, int z) {
            return (x >> 4) == cx && (z >> 4) == cz && y >= levelMinY && y < levelMinY + levelSections * 16;
        }

        @Override
        public int blockState(int x, int y, int z) {
            return inside(x, y, z) ? col.getBlock(x & 15, y, z & 15) : ChunkSection.AIR;
        }

        @Override
        public void setBlockState(int x, int y, int z, int stateId) {
            if (!inside(x, y, z)) return;
            col.setBlock(x & 15, y, z & 15, stateId);
            written = true;
        }

        @Override
        public String biome(int qx, int qy, int qz) {
            int dq0 = levelMinY >> 2;
            int y = Math.max(0, Math.min(levelSections * 4 - 1, qy - dq0));
            return biomeName(col.sections()[y >> 2].getBiome(qx & 3, y & 3, qz & 3));
        }
    }

    /**
     * 바뀐 생성기로 만드는 청크(바닐라 ChunkStatus BIOMES → NOISE → SURFACE). 바이옴은 바뀐 생성기의 바이옴 원천, 노이즈·표면은 바뀐 생성기의
     * fillFromNoise·buildSurface 이고 원래 생성기의 그 단계(바닐라 노이즈 + Bukkit 훅)는 nativeStep 이다.
     */
    private Generated generateOverridden(int chunkX, int chunkZ, org.domi.furnace.server.world.gen.structure.Beardifier beard,
                                         ReplacedGenerator o) {
        int minY = settings.minY();
        NoiseChunk nc = new NoiseChunk(chunkX, chunkZ, router, settings, reg);
        Aquifer aquifer = settings.aquifersEnabled()
            ? new NoiseBasedAquifer(nc, chunkX, chunkZ, router, settings, router.aquiferRandom(), stoneId, waterId, lavaId)
            : new DisabledAquifer(settings.seaLevel(), settings.lavaFloorY(), waterId, lavaId);
        nc.setBeardifier(beard);
        GenHooks hooks = genHooks;
        int[] biomeIds = overrideChunkBiomes(o, chunkX, chunkZ);
        chunkBiomeCache.put(chunkKey(chunkX, chunkZ), biomeIds.clone());
        ChunkColumn col = new ChunkColumn(0, reg.directBits(), biomeDirectBits, levelMinY, levelSections);
        col.loadGenerated(new int[levelSections * 4096], biomeIds);
        Stage stage = new Stage(col, chunkX, chunkZ);
        boolean[] biomesChanged = {false};
        o.fillFromNoise(stage, () -> {
            boolean vanillaNoise = hooks == null || hooks.vanilla(org.domi.furnace.api.worldgen.GenerationStage.NOISE, chunkX, chunkZ);
            if (vanillaNoise) {
                int[] blockIds = nc.generateBlockIds(stoneId, aquifer);
                if (blockIds.length != levelSections * 4096) {
                    int[] full = new int[levelSections * 4096];
                    System.arraycopy(blockIds, 0, full, (minY - levelMinY) * 256, blockIds.length);
                    blockIds = full;
                }
                if (!stage.written) col.loadGenerated(blockIds, biomeIds);
                else {
                    // 바닐라 doFill 은 공기 아닌 칸만 놓는다 — 플러그인이 먼저 쓴 칸은 노이즈가 공기인 곳에서 남는다
                    for (int i = 0; i < blockIds.length; i++) {
                        if (ChunkSection.isAir(blockIds[i])) continue;
                        int y = levelMinY + (i >> 8);
                        col.setBlock(i & 15, y, (i >> 4) & 15, blockIds[i]);
                    }
                }
                nc.transferFluidMarks(col);
            }
            if (hooks != null) biomesChanged[0] |= hooks.chunkStage(org.domi.furnace.api.worldgen.GenerationStage.NOISE, col, chunkX, chunkZ, biomeIds);
        });
        o.buildSurface(stage, () -> {
            if (hooks == null || hooks.vanilla(org.domi.furnace.api.worldgen.GenerationStage.SURFACE, chunkX, chunkZ)) {
                surfaceSystem.buildSurface(col, biomeIds, nc, chunkX, chunkZ);
            }
            if (hooks != null) biomesChanged[0] |= hooks.chunkStage(org.domi.furnace.api.worldgen.GenerationStage.SURFACE, col, chunkX, chunkZ, biomeIds);
        });
        if (biomesChanged[0]) chunkBiomeCache.put(chunkKey(chunkX, chunkZ), biomeIds.clone());
        col.rebuildHeightmapsAfterSurface();
        col.clearDirty();
        return new Generated(col, biomeIds, nc, aquifer);
    }

    private enum HeightKind {
        WORLD_SURFACE,
        MOTION_BLOCKING,
        OCEAN_FLOOR
    }

    private record SpawnSearchResult(int x, int z, long fitness) {}

    private record Parameter(long min, long max) {
        long distance(long value) {
            long above = value - max;
            long below = min - value;
            return above > 0L ? above : Math.max(below, 0L);
        }
    }

    private record SpawnTarget(
        Parameter temperature,
        Parameter humidity,
        Parameter continentalness,
        Parameter erosion,
        Parameter depth,
        Parameter weirdness,
        long offset
    ) {
        long fitness(long[] target) {
            long fit = offset * offset;
            fit += square(temperature.distance(target[0]));
            fit += square(humidity.distance(target[1]));
            fit += square(continentalness.distance(target[2]));
            fit += square(erosion.distance(target[3]));
            fit += square(depth.distance(target[4]));
            fit += square(weirdness.distance(target[5]));
            return fit;
        }

        private static long square(long value) {
            return value * value;
        }
    }
}
