package net.minecraft.world.level.chunk;

/**
 * 바닐라 청크 생성기(Mojang 이름, T-203 — {@code ServerChunkCache#getGenerator()}). 값은 그 월드의 생성기를 가리키는 손잡이다: 플러그인이 이것을 담은
 * {@code LevelStem} 으로 {@code ServerLevel} 을 만들면 같은 생성 설정의 임시 월드가 된다. 바이옴 원천은 손잡이만 있고, 구조물 찾기 등 다른 기능은 아직 없다.
 */
@org.domi.furnace.compat.nms.NmsInheritable   // 생성기 바꿔 끼우기(Terra NMSChunkGeneratorDelegate — 바닐라 생성자로 만들고 단계 메서드를 재정의한다)
class ChunkGenerator {

    private final org.domi.furnace.api.world.World world;

    protected ChunkGenerator(org.domi.furnace.api.world.World world) { this.world = world; }

    /**
     * 바닐라 생성자: 플러그인이 만드는 생성기(Terra 의 생성기 바꿔 끼우기 — 월드에 묶이지 않는다, {@link #furnaceWorld()} 는 null). 바닐라처럼 받은 바이옴 원천을
     * {@link #getBiomeSource()} 가 준다. 바닐라의 지형지물 단계 표(featuresPerStep)는 만들지 않는다 — 장식은 원래 생성기의 단계가 한다.
     */
    public ChunkGenerator(net.minecraft.world.level.biome.BiomeSource biomeSource) {
        this.world = null;
        this.biomeSource = java.util.Objects.requireNonNull(biomeSource, "biomeSource");
    }

    /**
     * 바닐라 applyBiomeDecoration(구조물 조각·지형지물 — Paper 는 Bukkit populator 까지): 그 청크 장식 단계에서 원래 생성기의 장식을 돌린다. 바꿔 끼운 생성기가
     * 원래 생성기 객체로 부르거나 덮지 않고 물려받은 자리다(바닐라 기본 몸통과 같은 일). 그 밖의 때는 {@code UnsupportedNmsCall}.
     */
    public void applyBiomeDecoration(net.minecraft.world.level.WorldGenLevel level, ChunkAccess chunk, net.minecraft.world.level.StructureManager structureManager) {
        org.domi.furnace.compat.nms.NmsGeneratorSwap.nativeStep(org.domi.furnace.compat.nms.NmsGeneratorSwap.Stage.DECORATION, chunk);
    }

    /** 이 생성기를 가진 월드(호환 모듈 전용 — 플러그인이 직접 만든 생성기면 null). */
    public final org.domi.furnace.api.world.World furnaceWorld() { return world; }

    private volatile net.minecraft.world.level.biome.BiomeSource biomeSource;

    /** 바닐라 getBiomeSource: 이 생성기의 바이옴 원천 손잡이(같은 생성기는 같은 객체, T-211 2단계). */
    public net.minecraft.world.level.biome.BiomeSource getBiomeSource() {
        var b = biomeSource;
        if (b == null) {
            synchronized (this) {
                b = biomeSource;
                if (b == null) biomeSource = b = new net.minecraft.world.level.biome.BiomeSource(world) {
                    /** 바닐라 getNoiseBiome: 그 월드 생성기의 바이옴(quart 좌표). 기후 표본기는 보지 않는다(서버 생성기의 것). */
                    @Override
                    public net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> getNoiseBiome(int x, int y, int z,
                            net.minecraft.world.level.biome.Climate.Sampler sampler) {
                        return org.domi.furnace.compat.nms.NmsChunks.biome(
                                org.domi.furnace.api.Furnace.server().internals().generators().nativeNoiseBiome(world, x, y, z));
                    }

                    @Override
                    protected java.util.stream.Stream<net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>> collectPossibleBiomes() {
                        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("BiomeSource#collectPossibleBiomes",
                                "the biomes of a Furnace world's generator are not listed by the NMS shim");
                    }
                };
            }
        }
        return b;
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
