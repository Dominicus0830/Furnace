package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldInitEvent;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.domi.furnace.compat.nms.NmsChunks;
import org.domi.furnace.compat.nms.NmsStageChunk;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/**
 * 생성기 바꿔 끼우기(2026-12-16, Terra 꼴): WorldInitEvent 처리기가 {@code ChunkMap.worldGenContext} 를 리플렉션으로 바꿔 자기 NMS 생성기를 끼우면,
 * 서버 생성이 그 생성기의 단계를 부르고, 그 생성기가 원래 생성기 객체로 부른 단계는 서버의 원래 단계(Bukkit 생성기 노이즈)로 돈다.
 */
class NmsGeneratorSwapTest {

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { RecorderPlugin.reset(); }

    /** Bukkit 생성기(Terra 의 BukkitChunkGeneratorWrapper 자리): 노이즈 단계에서 y -64..39 를 돌로 채운다. */
    static final class StoneBelow40 extends ChunkGenerator {
        @Override
        public void generateNoise(WorldInfo w, Random random, int x, int z, ChunkData data) {
            data.setRegion(0, -64, 0, 16, 40, 16, Material.STONE);
        }
    }

    /** 바꿔 끼운 바이옴 원천: 늘 사막. */
    static final class DesertSource extends BiomeSource {
        @Override
        protected Stream<Holder<net.minecraft.world.level.biome.Biome>> collectPossibleBiomes() { return Stream.of(NmsChunks.biome("minecraft:desert")); }

        @Override
        public Holder<net.minecraft.world.level.biome.Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) { return NmsChunks.biome("minecraft:desert"); }
    }

    /** Terra NMSChunkGeneratorDelegate 꼴: 노이즈는 원래 생성기 + 금 블록 하나, 지표·동굴 없음, 장식·몹·높이 값은 원래 생성기. */
    static final class Swapped extends net.minecraft.world.level.chunk.ChunkGenerator {
        final net.minecraft.world.level.chunk.ChunkGenerator vanilla;
        final AtomicInteger surfaces = new AtomicInteger(), carvers = new AtomicInteger(), decorations = new AtomicInteger();

        Swapped(net.minecraft.world.level.chunk.ChunkGenerator vanilla) {
            super(new DesertSource());
            this.vanilla = vanilla;
        }

        @Override
        public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState, StructureManager structureManager, ChunkAccess chunk) {
            return vanilla.fillFromNoise(blender, randomState, structureManager, chunk).thenApply(c -> {
                assertSame(structureManager.level.getMinecraftWorld(), structureManager.level, "Terra 가 리플렉션으로 읽는 level 칸");
                ((NmsStageChunk) c).setBlockState(new BlockPos(1, 100, 2), Blocks.GOLD_BLOCK.defaultBlockState(), false);
                return c;
            });
        }

        @Override
        public void buildSurface(WorldGenRegion region, StructureManager structureManager, RandomState randomState, ChunkAccess chunk) { surfaces.incrementAndGet(); }

        @Override
        public void applyCarvers(WorldGenRegion region, long seed, RandomState randomState, BiomeManager biomeManager, StructureManager structureManager,
                                 ChunkAccess chunk, GenerationStep.Carving step) { carvers.incrementAndGet(); }

        @Override
        public void applyBiomeDecoration(net.minecraft.world.level.WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
            decorations.incrementAndGet();
            vanilla.applyBiomeDecoration(level, chunk, structureManager);
        }

        @Override
        public void spawnOriginalMobs(WorldGenRegion region) { vanilla.spawnOriginalMobs(region); }

        @Override
        public int getGenDepth() { return vanilla.getGenDepth(); }

        @Override
        public int getSeaLevel() { return vanilla.getSeaLevel(); }

        @Override
        public int getMinY() { return vanilla.getMinY(); }

        @Override
        public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState randomState) { return 41; }

        @Override
        public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState randomState) {
            return vanilla.getBaseColumn(x, z, level, randomState);
        }
    }

    /** WorldInitEvent 에서 생성 문맥을 바꿔 끼우는 처리기(Terra NMSInjectListener 꼴). */
    static final class Injector implements Listener {
        volatile Swapped swapped;

        @EventHandler
        public void on(WorldInitEvent e) throws Exception {
            if (!(e.getWorld().getGenerator() instanceof StoneBelow40)) return;
            var level = ((org.bukkit.craftbukkit.CraftWorld) e.getWorld()).getHandle();
            var vanilla = level.getChunkSource().getGenerator();
            ChunkMap map = level.getChunkSource().chunkMap;
            WorldGenContext old = map.worldGenContext;
            swapped = new Swapped(vanilla);
            var f = ChunkMap.class.getDeclaredField("worldGenContext");
            f.setAccessible(true);
            f.set(map, new WorldGenContext(old.level(), swapped, old.structureManager(), old.lightEngine(), old.mainThreadMailBox()));
        }
    }

    @Test
    void swappedGeneratorBuildsChunksFromTheOriginalStepsItCalls() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).multiWorld(true).pluginJar(jar).start()) {
            Injector inj = new Injector();
            Bukkit.getPluginManager().registerEvents(inj, Bukkit.getPluginManager().getPlugin("Recorder"));
            World w = Bukkit.createWorld(new WorldCreator("swapped").seed(42L).generator(new StoneBelow40()));
            assertNotNull(inj.swapped, "WorldInitEvent 에서 바꿔 끼웠다");
            var level = ((org.bukkit.craftbukkit.CraftWorld) w).getHandle();
            assertSame(inj.swapped, level.getChunkSource().getGenerator(), "Paper: getGenerator 는 생성 문맥의 생성기");
            assertNotSame(inj.swapped, level.getChunkSource().chunkMap.furnaceNativeGenerator());

            var fw = ((org.bukkit.craftbukkit.CraftWorld) w).furnaceHandle();
            assertTrue(fw.loadChunkAsync(2, 3, true).get(60, TimeUnit.SECONDS));
            Object[] got = fw.scheduler(new org.domi.furnace.api.world.BlockPos(32, 0, 48)).submit(() -> new Object[] {
                    w.getBlockAt(33, 100, 50).getType().name(),   // 바꾼 생성기가 놓은 금 블록(청크 안 자리 1, 2)
                    w.getBlockAt(40, 30, 55).getType().name(),    // 원래 생성기(Bukkit generateNoise)의 돌
                    w.getBlockAt(40, 45, 55).getType().name(),
                    w.getBiome(40, 30, 55),
            }).get(60, TimeUnit.SECONDS);
            assertEquals("GOLD_BLOCK", got[0]);
            assertEquals("STONE", got[1]);
            assertEquals("AIR", got[2]);
            assertEquals(org.bukkit.block.Biome.DESERT, got[3], "바이옴은 바꾼 원천");
            assertTrue(inj.swapped.surfaces.get() > 0, "지표 단계는 바꾼 생성기가 받는다");
            assertTrue(inj.swapped.carvers.get() > 0, "동굴 단계도");
        }
    }
}
