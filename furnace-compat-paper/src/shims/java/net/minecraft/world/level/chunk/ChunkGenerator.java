package net.minecraft.world.level.chunk;

/**
 * 바닐라 청크 생성기(Mojang 이름, T-203 — {@code ServerChunkCache#getGenerator()}). 두 가지다(설계 docs/compat/plugin-world-generation-2026-12-22.md).
 * <ul>
 *   <li>서버 월드의 생성기: 그 월드의 생성기를 가리키는 손잡이. 플러그인이 이것을 담은 {@code LevelStem} 으로 {@code ServerLevel} 을 만들면 같은 생성 설정의 임시
 *       월드가 된다. 단계 메서드는 서버가 그 단계를 돌리는 동안에는 서버의 단계이고, 플러그인이 만든 청크를 받으면 Paper 몸통이다.</li>
 *   <li>플러그인이 만든 생성기({@link #furnaceWorld()} 가 null): Paper 몸통이다.</li>
 * </ul>
 */
@org.domi.furnace.compat.nms.NmsInheritable   // 생성기 바꿔 끼우기(Terra NMSChunkGeneratorDelegate — 바닐라 생성자로 만들고 단계 메서드를 재정의한다)
class ChunkGenerator {

    private final org.domi.furnace.api.world.World world;

    // Paper 칸(이름·서술자 그대로 — 껍데기 몸통 복사가 읽는다)
    protected final net.minecraft.world.level.biome.BiomeSource biomeSource;
    private final java.util.function.Supplier<java.util.List<net.minecraft.world.level.biome.FeatureSorter.StepFeatureData>> featuresPerStep;
    public final java.util.function.Function<net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>,
            net.minecraft.world.level.biome.BiomeGenerationSettings> generationSettingsGetter;

    protected ChunkGenerator(org.domi.furnace.api.world.World world) { this(world, worldBiomes(world), h -> h.value().getGenerationSettings()); }

    /**
     * 바닐라 생성자: 플러그인이 만드는 생성기(Terra 의 생성기 바꿔 끼우기 — 월드에 묶이지 않는다, {@link #furnaceWorld()} 는 null). 바닐라처럼 받은 바이옴 원천을
     * {@link #getBiomeSource()} 가 준다.
     */
    public ChunkGenerator(net.minecraft.world.level.biome.BiomeSource biomeSource) { this(null, biomeSource, h -> h.value().getGenerationSettings()); }

    /** 바닐라 생성자: 바이옴마다의 생성 설정을 플러그인이 정한다. */
    public ChunkGenerator(net.minecraft.world.level.biome.BiomeSource biomeSource, java.util.function.Function<net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>,
            net.minecraft.world.level.biome.BiomeGenerationSettings> generationSettingsGetter) {
        this(null, biomeSource, generationSettingsGetter);
    }

    private ChunkGenerator(org.domi.furnace.api.world.World world, net.minecraft.world.level.biome.BiomeSource biomeSource,
            java.util.function.Function<net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>, net.minecraft.world.level.biome.BiomeGenerationSettings> settings) {
        this.world = world;
        this.biomeSource = java.util.Objects.requireNonNull(biomeSource, "biomeSource");
        this.generationSettingsGetter = settings;
        this.featuresPerStep = com.google.common.base.Suppliers.memoize(() -> net.minecraft.world.level.biome.FeatureSorter.buildFeaturesPerStep(
                java.util.List.copyOf(biomeSource.furnacePossibleBiomes()), b -> settings.apply(b).features(), true));
    }

    /** 이 청크의 단계를 Paper 몸통으로 하는가: 플러그인이 만든 청크이거나 플러그인이 만든 생성기다(호환 모듈 전용). */
    protected final boolean furnacePaperStep(ChunkAccess chunk) { return world == null || chunk != null && chunk.furnaceLoose(); }

    /**
     * 바닐라 applyBiomeDecoration(구조물 조각·지형지물 — Paper 는 Bukkit populator 까지): 서버의 그 청크 장식 단계 안이면 서버의 장식을 돌린다(바꿔 끼운 생성기가
     * 원래 생성기 객체로 부르거나 덮지 않고 물려받은 자리 — 바닐라 기본 몸통과 같은 일). 그 밖의 때는 플러그인이 만든 청크·생성기만 된다.
     */
    public void applyBiomeDecoration(net.minecraft.world.level.WorldGenLevel level, ChunkAccess chunk, net.minecraft.world.level.StructureManager structureManager) {
        if (furnacePaperStep(chunk) && !org.domi.furnace.compat.nms.NmsGeneratorSwap.inStep(org.domi.furnace.compat.nms.NmsGeneratorSwap.Stage.DECORATION, chunk)) {
            furnacePaperDecoration(level, chunk, structureManager);
            return;
        }
        org.domi.furnace.compat.nms.NmsGeneratorSwap.nativeStep(org.domi.furnace.compat.nms.NmsGeneratorSwap.Stage.DECORATION, chunk);
    }

    @org.domi.furnace.compat.nms.NmsPaperBody("applyBiomeDecoration")
    private void furnacePaperDecoration(net.minecraft.world.level.WorldGenLevel level, ChunkAccess chunk, net.minecraft.world.level.StructureManager structureManager) {
        throw org.domi.furnace.compat.nms.NmsGeneratorSwap.noPaperBody("applyBiomeDecoration");
    }

    /** 바닐라 findNearestMapStructure: 서버 월드에서 찾으면 서버의 찾기({@code /locate}·탐험 지도와 같은 것), 플러그인이 만든 생성기면 Paper 몸통. */
    public com.mojang.datafixers.util.Pair<net.minecraft.core.BlockPos, net.minecraft.core.Holder<net.minecraft.world.level.levelgen.structure.Structure>> findNearestMapStructure(
            net.minecraft.server.level.ServerLevel level, net.minecraft.core.HolderSet<net.minecraft.world.level.levelgen.structure.Structure> structures,
            net.minecraft.core.BlockPos center, int radius, boolean skipReferencedStructures) {
        if (world == null) return furnacePaperFindStructure(level, structures, center, radius, skipReferencedStructures);
        return org.domi.furnace.compat.nms.NmsStructures.findNearest(level, structures, center, radius, skipReferencedStructures);
    }

    @org.domi.furnace.compat.nms.NmsPaperBody("findNearestMapStructure")
    private com.mojang.datafixers.util.Pair<net.minecraft.core.BlockPos, net.minecraft.core.Holder<net.minecraft.world.level.levelgen.structure.Structure>> furnacePaperFindStructure(
            net.minecraft.server.level.ServerLevel level, net.minecraft.core.HolderSet<net.minecraft.world.level.levelgen.structure.Structure> structures,
            net.minecraft.core.BlockPos center, int radius, boolean skipReferencedStructures) {
        throw org.domi.furnace.compat.nms.NmsGeneratorSwap.noPaperBody("findNearestMapStructure");
    }

    /** 이 생성기를 가진 월드(호환 모듈 전용 — 플러그인이 직접 만든 생성기면 null). */
    public final org.domi.furnace.api.world.World furnaceWorld() { return world; }

    /** 바닐라 getBiomeSource: 이 생성기의 바이옴 원천(같은 생성기는 같은 객체, T-211 2단계). */
    public net.minecraft.world.level.biome.BiomeSource getBiomeSource() { return biomeSource; }

    /** 바닐라 createState: 이 생성기로 만드는 월드의 구조물 배치(묶음마다 어느 청크에 놓을지). 평지 생성기는 따로 고른다({@code FlatLevelSource}). */
    public ChunkGeneratorStructureState createState(net.minecraft.core.HolderLookup<net.minecraft.world.level.levelgen.structure.StructureSet> structureSets,
            net.minecraft.world.level.levelgen.RandomState randomState, long seed, org.spigotmc.SpigotWorldConfig conf) {
        return ChunkGeneratorStructureState.createForNormal(randomState, seed, biomeSource, structureSets, conf);
    }

    private static net.minecraft.world.level.biome.BiomeSource worldBiomes(org.domi.furnace.api.world.World world) {
        var paper = org.domi.furnace.compat.nms.NmsBiomeSources.of(world);
        return paper != null ? paper : new WorldBiomes(world);
    }

    /** 서버 월드 생성기의 바이옴 원천 — 바닐라와 같은 클래스로 만들 수 없을 때(코덱 라이브러리나 Paper 몸통이 없을 때) 쓴다. */
    private static final class WorldBiomes extends net.minecraft.world.level.biome.BiomeSource {

        WorldBiomes(org.domi.furnace.api.world.World world) { super(world); }

        /** 바닐라 getNoiseBiome: 그 월드 생성기의 바이옴(quart 좌표). 기후 표본기는 보지 않는다(서버 생성기의 것). */
        @Override
        public net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> getNoiseBiome(int x, int y, int z, net.minecraft.world.level.biome.Climate.Sampler sampler) {
            return org.domi.furnace.compat.nms.NmsChunks.biome(org.domi.furnace.api.Furnace.server().internals().generators().nativeNoiseBiome(furnaceWorld(), x, y, z));
        }

        @Override
        protected java.util.stream.Stream<net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>> collectPossibleBiomes() {
            return org.domi.furnace.api.Furnace.server().internals().generators().nativePossibleBiomes(furnaceWorld()).stream()
                    .map(org.domi.furnace.compat.nms.NmsChunks::biome);
        }
    }

    /** 호환 모듈 전용: 그 월드의 생성기 종류에 맞는 바닐라 클래스로. */
    public static ChunkGenerator of(org.domi.furnace.api.world.World world) {
        return switch (org.domi.furnace.api.Furnace.server().internals().scratchWorlds().generatorKind(world)) {
            case "flat" -> new net.minecraft.world.level.levelgen.FlatLevelSource(world);
            case "debug" -> new net.minecraft.world.level.levelgen.DebugLevelSource(world);
            default -> new net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator(world);
        };
    }
}
