package net.minecraft.world.level.levelgen;

import net.minecraft.core.Holder;
import net.minecraft.world.level.chunk.ChunkGenerator;

/** 바닐라 노이즈 생성기(Mojang 이름, T-203). */
class NoiseBasedChunkGenerator {

    /**
     * 바닐라 노이즈 설정 칸. FAWE {@code PaperweightRegen} 이 정적 초기화에서 이름으로 찾는다(없으면 그 클래스가 올라오지 않는다). 노이즈 설정 값은
     * 아직 비추지 않아 null 이다.
     */
    private final Holder<Object> settings = null;

    /** 호환 모듈 전용. */
    public NoiseBasedChunkGenerator(org.domi.furnace.api.world.World world) { super(world); }

    // ---- 원래 생성기 단계(생성기 바꿔 끼우기, 2026-12-16): 바꿔 끼운 플러그인 생성기가 이 원래 생성기 객체의 메서드를 부르는 자리다.
    //      그 청크를 만드는 동안만 서버의 그 단계를 돌리고, 그 밖의 때는 UnsupportedNmsCall(NmsGeneratorSwap).

    @Override
    public java.util.concurrent.CompletableFuture<net.minecraft.world.level.chunk.ChunkAccess> fillFromNoise(net.minecraft.world.level.levelgen.blending.Blender blender,
            RandomState randomState, net.minecraft.world.level.StructureManager structureManager, net.minecraft.world.level.chunk.ChunkAccess chunk) {
        org.domi.furnace.compat.nms.NmsGeneratorSwap.nativeStep(org.domi.furnace.compat.nms.NmsGeneratorSwap.Stage.NOISE, chunk);
        return java.util.concurrent.CompletableFuture.completedFuture(chunk);
    }

    @Override
    public void buildSurface(net.minecraft.server.level.WorldGenRegion region, net.minecraft.world.level.StructureManager structureManager, RandomState randomState,
                             net.minecraft.world.level.chunk.ChunkAccess chunk) {
        org.domi.furnace.compat.nms.NmsGeneratorSwap.nativeStep(org.domi.furnace.compat.nms.NmsGeneratorSwap.Stage.SURFACE, chunk);
    }

    @Override
    public void applyCarvers(net.minecraft.server.level.WorldGenRegion region, long seed, RandomState randomState, net.minecraft.world.level.biome.BiomeManager biomeManager,
                             net.minecraft.world.level.StructureManager structureManager, net.minecraft.world.level.chunk.ChunkAccess chunk, GenerationStep.Carving step) {
        org.domi.furnace.compat.nms.NmsGeneratorSwap.nativeStep(org.domi.furnace.compat.nms.NmsGeneratorSwap.Stage.CARVERS, chunk);
    }

    @Override
    public void spawnOriginalMobs(net.minecraft.server.level.WorldGenRegion region) {
        org.domi.furnace.compat.nms.NmsGeneratorSwap.nativeStep(org.domi.furnace.compat.nms.NmsGeneratorSwap.Stage.MOBS, null);
    }

    @Override
    public int getGenDepth() { return org.domi.furnace.compat.nms.NmsGeneratorSwap.genDepth(this); }

    @Override
    public int getSeaLevel() { return org.domi.furnace.compat.nms.NmsGeneratorSwap.seaLevel(this); }

    @Override
    public int getMinY() { return org.domi.furnace.compat.nms.NmsGeneratorSwap.minY(this); }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, net.minecraft.world.level.LevelHeightAccessor level, RandomState randomState) {
        return org.domi.furnace.compat.nms.NmsGeneratorSwap.baseHeight(this, x, z, type);
    }

    @Override
    public net.minecraft.world.level.NoiseColumn getBaseColumn(int x, int z, net.minecraft.world.level.LevelHeightAccessor level, RandomState randomState) {
        return org.domi.furnace.compat.nms.NmsGeneratorSwap.baseColumn(this, x, z);
    }
}
