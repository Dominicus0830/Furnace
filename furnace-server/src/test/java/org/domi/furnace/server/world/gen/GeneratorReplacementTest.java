// 생성기 덮어쓰기(ReplacedGenerator, 12-16 Terra): 바뀐 생성기의 바이옴·노이즈·높이가 청크 생성에 쓰이고 원래 단계는 nativeStep 으로만 돈다.
package org.domi.furnace.server.world.gen;

import static org.junit.jupiter.api.Assertions.*;

import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.gen.structure.TerrainAccess;
import org.junit.jupiter.api.Test;

class GeneratorReplacementTest {

    private static final BlockRegistry REG = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final RegistrySet REGS = RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt");

    /** 돌 바닥(y ≤ 10)만 놓고 원래 노이즈는 부르지 않는 생성기, 바이옴은 전부 사막. */
    private static class Flat implements ReplacedGenerator {
        final int stone = REG.defaultStateId("minecraft:stone");
        final AtomicInteger nativeSurface = new AtomicInteger();

        @Override public String noiseBiome(int qx, int qy, int qz) { return "minecraft:desert"; }

        @Override public Set<String> possibleBiomes() { return Set.of("minecraft:desert"); }

        @Override
        public void fillFromNoise(ReplacedGenerator.StageChunk chunk, Runnable nativeStep) {
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = chunk.minY(); y <= 10; y++) {
                chunk.setBlockState(chunk.chunkX() * 16 + x, y, chunk.chunkZ() * 16 + z, stone);
            }
        }

        @Override
        public void buildSurface(ReplacedGenerator.StageChunk chunk, Runnable nativeStep) {
            nativeSurface.incrementAndGet();
            assertEquals("minecraft:desert", chunk.biome(chunk.chunkX() * 4, 0, chunk.chunkZ() * 4));
        }

        @Override
        public OptionalInt baseHeight(int heightmap, int x, int z) { return OptionalInt.of(11); }
    }

    @Test
    void replacedGeneratorDecidesBiomesNoiseAndHeights() {
        NoiseWorldSource gen = NoiseWorldSource.overworld(20261216L, REG, REGS);
        int nativeHeight = gen.firstOccupiedHeight(TerrainAccess.HM_WORLD_SURFACE_WG, 8, 8);
        Flat f = new Flat();
        gen.generatorOverride(f);

        ChunkColumn col = gen.generateWorldChunk(0, 0).col();
        assertEquals(f.stone, col.getBlock(3, 10, 5));
        assertTrue(org.domi.furnace.server.world.ChunkSection.isAir(col.getBlock(3, 11, 5)), "no native noise above the floor");
        assertEquals(1, f.nativeSurface.get());
        int desert = REGS.indexOf("minecraft:worldgen/biome", "minecraft:desert");
        assertEquals(desert, gen.noiseBiome(0, 0, 0));
        assertEquals("minecraft:desert", gen.biomeAt(100, 64, -100));
        assertEquals(10, gen.firstOccupiedHeight(TerrainAccess.HM_WORLD_SURFACE_WG, 8, 8));
        // 원래 생성기 질의는 바뀐 생성기를 보지 않는다(구조물 동심원 위치 등)
        assertEquals(nativeHeight, gen.nativeFirstOccupiedHeight(TerrainAccess.HM_WORLD_SURFACE_WG, 8, 8));
        // 바이옴 찾기(/locate biome)는 바뀐 생성기의 바이옴에서, 원래 장식의 바이옴 거르기는 원래 원천으로
        assertEquals(Set.of(desert), gen.possibleBiomeIds());
        assertTrue(gen.nativePossibleBiomeNames().contains("minecraft:plains"));

        // 동물: 바뀐 생성기가 원래 단계를 부르지 않으면 놓지 않는다
        ReplacedGenerator noMobs = new Flat() {
            @Override public void spawnOriginalMobs(int cx, int cz, Runnable nativeStep) { }
        };
        gen.generatorOverride(noMobs);
        assertFalse(gen.spawnsOriginalMobs(0, 0));
        gen.generatorOverride(f);
        assertTrue(gen.spawnsOriginalMobs(0, 0));

        // 떼면 원래대로
        gen.generatorOverride(null);
        assertEquals(nativeHeight, gen.firstOccupiedHeight(TerrainAccess.HM_WORLD_SURFACE_WG, 8, 8));
    }

    @Test
    void nativeNoiseRunsWhenCalled() {
        NoiseWorldSource gen = NoiseWorldSource.overworld(20261216L, REG, REGS);
        int[] plain = blocks(gen.generateWorldChunk(2, 3).col());
        gen.generatorOverride(new ReplacedGenerator() {
            @Override public String noiseBiome(int qx, int qy, int qz) { return gen.nativeBiomeNameAtQuart(qx, qy, qz); }

            @Override public Set<String> possibleBiomes() { return gen.nativePossibleBiomeNames(); }
        });
        // 바이옴 원천이 같고 모든 단계가 원래 단계면 같은 청크
        assertArrayEquals(plain, blocks(gen.generateWorldChunk(2, 3).col()));
    }

    private static int[] blocks(ChunkColumn col) {
        int[] out = new int[16 * 16 * 384];
        int i = 0;
        for (int y = -64; y < 320; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) out[i++] = col.getBlock(x, y, z);
        return out;
    }
}
