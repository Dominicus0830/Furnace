package net.minecraft.world.level.levelgen.structure;

import net.minecraft.world.level.levelgen.structure.Structure.StructureSettings;

/**
 * 구조물(Mojang 이름 shim, N2b-6). 레지스트리에 있는 구조물을 서로 구별하고 종류 이름을 읽는다. T-211 2단계: {@link #generate} 는 서버의 구조물
 * 생성 코드(바닐라 1.21.1 이식)로 시작을 만든다. 설정({@code biomes()}·{@code step()} 등)은 서버 구조물 정의를 읽는다. 그 밖의 생성({@code findGenerationPoint})은 없다.
 */
class Structure {

    private final String typeId;

    /** 바닐라 {@code settings}(바이옴·몹 겹쳐쓰기·단계·지형 적응). 등록된 서버 구조물은 처음 물을 때 서버 정의에서 채운다. */
    protected StructureSettings settings;

    /** 호환 모듈 전용 — 구조물 종류 id(예: minecraft:jigsaw). */
    protected Structure(String typeId) { this.typeId = typeId; this.settings = null; }

    /** 바닐라 생성자(플러그인·생성 껍데기 하위 클래스가 부른다). 레지스트리 밖의 구조물이라 종류 id 는 없다(null). */
    protected Structure(StructureSettings settings) { this.typeId = null; this.settings = settings; }

    /** Furnace: 이 구조물의 종류 id(JSON 의 type). */
    public final String furnaceTypeId() { return typeId != null ? typeId : type().furnaceKey(); }

    /** 바닐라 Structure#type — 이 구조물의 종류. */
    public StructureType<?> type() { return FurnaceStructureType.of(typeId); }

    /**
     * 바닐라 Structure#generate: 그 월드 생성기로 시작 자리를 찾고, 그 자리 바이옴이 validBiome 을 지나면 조각을 만든다. 유효하지 않으면
     * {@link StructureStart#INVALID_START}. 생성기·바이옴 원천·난수 상태·구조물 관리자·시드·높이는 한 월드의 것이어야 한다
     * ({@code ServerLevel} 의 getChunkSource().getGenerator()·getBiomeSource()·randomState()·getStructureManager()·getSeed()) — 아니면
     * {@link org.domi.furnace.compat.nms.UnsupportedNmsCall}. 서버에 아직 없는 구조물 종류도 같다.
     * 플러그인이 만든 생성기(서버 월드에 묶이지 않는다)를 주면 받은 값들만으로 Paper 몸통이 만든다.
     */
    public StructureStart generate(net.minecraft.core.Holder<Structure> structure,
                                   net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,   // 1.21.4: 두 값은 Paper 가 프로파일러에만 쓴다
                                   net.minecraft.core.RegistryAccess registryAccess, net.minecraft.world.level.chunk.ChunkGenerator chunkGenerator,
                                   net.minecraft.world.level.biome.BiomeSource biomeSource, net.minecraft.world.level.levelgen.RandomState randomState,
                                   net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager structureTemplateManager, long seed,
                                   net.minecraft.world.level.ChunkPos chunkPos, int references, net.minecraft.world.level.LevelHeightAccessor heightAccessor,
                                   java.util.function.Predicate<net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>> validBiome) {
        if (chunkGenerator != null && chunkGenerator.furnaceWorld() == null) {
            return furnacePaperGenerate(structure, dimension, registryAccess, chunkGenerator, biomeSource, randomState, structureTemplateManager, seed, chunkPos, references, heightAccessor, validBiome);
        }
        return org.domi.furnace.compat.nms.NmsStructures.generate(this, registryAccess, chunkGenerator, biomeSource, randomState, structureTemplateManager,
                seed, chunkPos, references, heightAccessor, validBiome);
    }

    @org.domi.furnace.compat.nms.NmsPaperBody("generate")
    private StructureStart furnacePaperGenerate(net.minecraft.core.Holder<Structure> structure, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,
                                   net.minecraft.core.RegistryAccess registryAccess, net.minecraft.world.level.chunk.ChunkGenerator chunkGenerator,
                                   net.minecraft.world.level.biome.BiomeSource biomeSource, net.minecraft.world.level.levelgen.RandomState randomState,
                                   net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager structureTemplateManager, long seed,
                                   net.minecraft.world.level.ChunkPos chunkPos, int references, net.minecraft.world.level.LevelHeightAccessor heightAccessor,
                                   java.util.function.Predicate<net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>> validBiome) {
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("Structure#generate", "the body for a plugin-made chunk generator is not in the shells");
    }

    private StructureSettings furnaceSettings() {
        StructureSettings s = settings;
        if (s == null) settings = s = org.domi.furnace.compat.nms.NmsWorldgen.structureSettings(this);
        if (s == null) throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("Structure#settings", "the structure is not one of the server's registered structures");
        return s;
    }

    /** 바닐라 biomes: 이 구조물이 생기는 바이옴. */
    public net.minecraft.core.HolderSet<net.minecraft.world.level.biome.Biome> biomes() { return furnaceSettings().biomes(); }

    /** 바닐라 spawnOverrides: 구조물 안에서 바뀌는 몹 목록. */
    public java.util.Map<net.minecraft.world.entity.MobCategory, StructureSpawnOverride> spawnOverrides() { return furnaceSettings().spawnOverrides(); }

    /** 바닐라 step: 이 구조물을 놓는 장식 단계. */
    public net.minecraft.world.level.levelgen.GenerationStep.Decoration step() { return furnaceSettings().step(); }

    /** 바닐라 terrainAdaptation: 둘레 지형을 어떻게 맞추는가. */
    public TerrainAdjustment terrainAdaptation() { return furnaceSettings().terrainAdaptation(); }

    @Override
    public String toString() { return "Structure[" + typeId + "]"; }
}
