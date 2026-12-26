package net.minecraft.world.level.levelgen;

import net.minecraft.world.level.chunk.ChunkGenerator;
import org.domi.furnace.compat.nms.NmsGeneratorSwap;
import org.domi.furnace.compat.nms.NmsPaperBody;

/** 바닐라 디버그 생성기(모든 블록 상태 격자, Mojang 이름, T-203). */
class DebugLevelSource {

    /** 호환 모듈 전용. */
    public DebugLevelSource(org.domi.furnace.api.world.World world) { super(world); }

    @Override
    public void applyBiomeDecoration(net.minecraft.world.level.WorldGenLevel level, net.minecraft.world.level.chunk.ChunkAccess chunk,
                                     net.minecraft.world.level.StructureManager structureManager) {
        if (furnacePaperStep(chunk)) {
            furnacePaperApplyBiomeDecoration(level, chunk, structureManager);
            return;
        }
        super.applyBiomeDecoration(level, chunk, structureManager);
    }

    @NmsPaperBody("applyBiomeDecoration")
    private void furnacePaperApplyBiomeDecoration(net.minecraft.world.level.WorldGenLevel level, net.minecraft.world.level.chunk.ChunkAccess chunk,
                                     net.minecraft.world.level.StructureManager structureManager) { throw NmsGeneratorSwap.noPaperBody("applyBiomeDecoration"); }

    // ---- 원래 생성기 단계(생성기 바꿔 끼우기, 2026-12-16): 바꿔 끼운 플러그인 생성기가 이 원래 생성기 객체의 메서드를 부르는 자리다.
    //      그 청크를 만드는 동안만 서버의 그 단계를 돌리고, 그 밖의 때는 UnsupportedNmsCall(NmsGeneratorSwap).

    @Override
    public java.util.concurrent.CompletableFuture<net.minecraft.world.level.chunk.ChunkAccess> fillFromNoise(java.util.concurrent.Executor executor, net.minecraft.world.level.levelgen.blending.Blender blender,
            RandomState randomState, net.minecraft.world.level.StructureManager structureManager, net.minecraft.world.level.chunk.ChunkAccess chunk) {
        if (furnacePaperStep(chunk)) return furnacePaperFillFromNoise(executor, blender, randomState, structureManager, chunk);
        NmsGeneratorSwap.nativeStep(NmsGeneratorSwap.Stage.NOISE, chunk);
        return java.util.concurrent.CompletableFuture.completedFuture(chunk);
    }

    @NmsPaperBody("fillFromNoise")
    private java.util.concurrent.CompletableFuture<net.minecraft.world.level.chunk.ChunkAccess> furnacePaperFillFromNoise(java.util.concurrent.Executor executor, net.minecraft.world.level.levelgen.blending.Blender blender,
            RandomState randomState, net.minecraft.world.level.StructureManager structureManager, net.minecraft.world.level.chunk.ChunkAccess chunk) { throw NmsGeneratorSwap.noPaperBody("fillFromNoise"); }

    @Override
    public void buildSurface(net.minecraft.server.level.WorldGenRegion region, net.minecraft.world.level.StructureManager structureManager, RandomState randomState,
                             net.minecraft.world.level.chunk.ChunkAccess chunk) {
        if (furnacePaperStep(chunk)) {
            furnacePaperBuildSurface(region, structureManager, randomState, chunk);
            return;
        }
        NmsGeneratorSwap.nativeStep(NmsGeneratorSwap.Stage.SURFACE, chunk);
    }

    @NmsPaperBody("buildSurface")
    private void furnacePaperBuildSurface(net.minecraft.server.level.WorldGenRegion region, net.minecraft.world.level.StructureManager structureManager, RandomState randomState,
                             net.minecraft.world.level.chunk.ChunkAccess chunk) { throw NmsGeneratorSwap.noPaperBody("buildSurface"); }

    @Override
    public void applyCarvers(net.minecraft.server.level.WorldGenRegion region, long seed, RandomState randomState, net.minecraft.world.level.biome.BiomeManager biomeManager,
                             net.minecraft.world.level.StructureManager structureManager, net.minecraft.world.level.chunk.ChunkAccess chunk, GenerationStep.Carving step) {
        if (furnacePaperStep(chunk)) {
            furnacePaperApplyCarvers(region, seed, randomState, biomeManager, structureManager, chunk, step);
            return;
        }
        NmsGeneratorSwap.nativeStep(NmsGeneratorSwap.Stage.CARVERS, chunk);
    }

    @NmsPaperBody("applyCarvers")
    private void furnacePaperApplyCarvers(net.minecraft.server.level.WorldGenRegion region, long seed, RandomState randomState, net.minecraft.world.level.biome.BiomeManager biomeManager,
                             net.minecraft.world.level.StructureManager structureManager, net.minecraft.world.level.chunk.ChunkAccess chunk, GenerationStep.Carving step) { throw NmsGeneratorSwap.noPaperBody("applyCarvers"); }

    @Override
    public void spawnOriginalMobs(net.minecraft.server.level.WorldGenRegion region) {
        if (region != null) {
            furnacePaperSpawnOriginalMobs(region);
            return;
        }
        NmsGeneratorSwap.nativeStep(NmsGeneratorSwap.Stage.MOBS, null);
    }

    @NmsPaperBody("spawnOriginalMobs")
    private void furnacePaperSpawnOriginalMobs(net.minecraft.server.level.WorldGenRegion region) { throw NmsGeneratorSwap.noPaperBody("spawnOriginalMobs"); }

    @Override
    public int getGenDepth() {
        if (furnaceWorld() == null) return furnacePaperGetGenDepth();
        return NmsGeneratorSwap.genDepth(this);
    }

    @NmsPaperBody("getGenDepth")
    private int furnacePaperGetGenDepth() { throw NmsGeneratorSwap.noPaperBody("getGenDepth"); }

    @Override
    public int getSeaLevel() {
        if (furnaceWorld() == null) return furnacePaperGetSeaLevel();
        return NmsGeneratorSwap.seaLevel(this);
    }

    @NmsPaperBody("getSeaLevel")
    private int furnacePaperGetSeaLevel() { throw NmsGeneratorSwap.noPaperBody("getSeaLevel"); }

    @Override
    public int getMinY() {
        if (furnaceWorld() == null) return furnacePaperGetMinY();
        return NmsGeneratorSwap.minY(this);
    }

    @NmsPaperBody("getMinY")
    private int furnacePaperGetMinY() { throw NmsGeneratorSwap.noPaperBody("getMinY"); }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, net.minecraft.world.level.LevelHeightAccessor level, RandomState randomState) {
        if (furnaceWorld() == null) return furnacePaperGetBaseHeight(x, z, type, level, randomState);
        return NmsGeneratorSwap.baseHeight(this, x, z, type);
    }

    @NmsPaperBody("getBaseHeight")
    private int furnacePaperGetBaseHeight(int x, int z, Heightmap.Types type, net.minecraft.world.level.LevelHeightAccessor level, RandomState randomState) { throw NmsGeneratorSwap.noPaperBody("getBaseHeight"); }

    @Override
    public net.minecraft.world.level.NoiseColumn getBaseColumn(int x, int z, net.minecraft.world.level.LevelHeightAccessor level, RandomState randomState) {
        if (furnaceWorld() == null) return furnacePaperGetBaseColumn(x, z, level, randomState);
        return NmsGeneratorSwap.baseColumn(this, x, z);
    }

    @NmsPaperBody("getBaseColumn")
    private net.minecraft.world.level.NoiseColumn furnacePaperGetBaseColumn(int x, int z, net.minecraft.world.level.LevelHeightAccessor level, RandomState randomState) { throw NmsGeneratorSwap.noPaperBody("getBaseColumn"); }
}
