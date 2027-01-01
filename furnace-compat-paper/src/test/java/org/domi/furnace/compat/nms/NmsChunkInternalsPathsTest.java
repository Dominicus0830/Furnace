package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ca.spottedleaf.moonrise.patches.chunk_system.level.entity.EntityLookup;
import java.lang.reflect.Field;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.levelgen.Heightmap;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 표본 100개 중 청크 내부를 부르는 플러그인(2026-12-16 조사)의 1.21.1 길을 Mojang 이름으로 그대로 따라 한다:
 * GSit(월드 {@code getEntities()} 가 Moonrise {@code EntityLookup} 인지 보고 {@code addNewEntity}), Dynmap(청크 NBT 직렬화·블록 엔티티 표·머문 시간),
 * AxGraves(다른 스레드에서 청크 섹션·하이트맵 직접 쓰기, 청크 지도 받는 플레이어, 서버에 일 맡기기), Geyser(NMS 블록 상태·섹션 읽기),
 * LagFixer(시야·시뮬레이션 거리), Chunksmith(리플렉션으로 {@code chunkMap} → {@code worker}).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsChunkInternalsPathsTest {

    FurnaceTestServer server;
    TestPlayer tp;
    CraftWorld world;
    ServerLevel level;
    int cx, cz;
    BlockPos at;
    ExecutorService pool;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("Paths");
        server.tick(3);
        var loc = tp.player().location();
        world = (CraftWorld) Compat.player(tp.player()).getWorld();
        level = world.getHandle();
        cx = Math.floorDiv((int) Math.floor(loc.x()), 16);
        cz = Math.floorDiv((int) Math.floor(loc.z()), 16);
        at = new BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()) + 6, (int) Math.floor(loc.z()));
        pool = Executors.newFixedThreadPool(2);
    }

    @AfterAll
    void stop() {
        pool.shutdownNow();
        server.close();
    }

    <T> T on(java.util.function.Supplier<T> task) { return server.onRegion(new org.domi.furnace.api.world.BlockPos(at.getX(), at.getY(), at.getZ()), task); }

    // ---- GSit

    /** GSit 1.21: {@code entity.level().getEntities()} 가 EntityLookup 이어야 Paper 길(addNewEntity)을 탄다 — 아니면 말없이 false. */
    @Test
    void gsitFindsTheEntityLookupThroughLevelGetEntities() {
        Level asLevel = level;
        var getter = asLevel.getEntities();
        assertInstanceOf(EntityLookup.class, getter, "Paper 의 Level#getEntities() 는 EntityLookup");
        assertSame(level.moonrise$getEntityLookup(), getter);
        UUID id = UUID.randomUUID();
        var e = on(() -> {
            var n = EntityType.byString("minecraft:pig").orElseThrow().create(level);
            n.absMoveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
            n.setUUID(id);
            assertTrue(((EntityLookup) asLevel.getEntities()).addNewEntity(n));
            return n;
        });
        assertEquals(id, getter.get(id).getUUID());
        assertEquals(e.getId(), getter.get(e.getId()).getId());
        assertTrue(((EntityLookup) getter).hasEntity(id));
        boolean listed = false;
        for (var x : getter.getAll()) listed |= x.getUUID().equals(id);
        assertTrue(listed, "getAll 에도 나온다");
        on(() -> {
            e.getBukkitEntity().remove();
            return null;
        });
    }

    // ---- Dynmap

    @Test
    void dynmapReadsBlockEntitiesInhabitedTimeAndChunkNbt() throws Exception {
        BlockPos chest = at.above();
        LevelChunk chunk = level.getChunk(cx, cz);
        assertNotNull(chunk);
        on(() -> {
            level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
            return null;
        });
        server.tick(2);
        assertTrue(chunk.blockEntities.containsKey(chest), "블록 엔티티 표에 상자");
        assertNotNull(chunk.blockEntities.get(chest));
        assertTrue(chunk.blockEntities.size() >= 1);
        assertEquals(chunk.getBlockEntitiesPos(), chunk.blockEntities.keySet());
        assertThrows(UnsupportedOperationException.class, () -> chunk.blockEntities.put(chest, null), "읽기 전용 보기");
        assertNull(chunk.getBlendingData(), "옛 판 청크를 받지 않아 블렌딩 자료가 없다");
        assertFalse(chunk.isOldNoiseGeneration());
        long inhabited = chunk.getInhabitedTime();
        assertTrue(inhabited >= 0, "아무 스레드(테스트 스레드는 주인이 아니다)에서 읽힌다");
        assertEquals(inhabited, on(chunk::getInhabitedTime) , "주인 스레드와 같은 값(틱 사이)");
        // 청크 직렬화: 소유 스레드든 아니든 서버가 디스크에 쓰는 꼴
        for (boolean owner : new boolean[] {false, true}) {
            CompoundTag tag = owner ? on(() -> ChunkSerializer.write(level, chunk)) : ChunkSerializer.write(level, chunk);
            assertEquals(cx, tag.getInt("xPos"));
            assertEquals(cz, tag.getInt("zPos"));
            assertEquals("minecraft:full", tag.getString("Status"));
            assertTrue(tag.contains("DataVersion"));
            assertFalse(tag.getList("sections", 10).isEmpty(), "섹션 목록");
        }
        on(() -> {
            level.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
            return null;
        });
    }

    /**
     * Dynmap 1.20.x(AsyncChunkProvider120): 렌더러 스레드가 청크 직렬화를 서버 실행기에 맡긴다. Paper 의 주 스레드처럼 region 청크의 예약 틱까지
     * 읽어야 한다 — 전역 스레드에서 빌림 구간 없이 돌면 ThreadOwnershipException 으로 지도를 하나도 못 그렸다.
     */
    @Test
    void serverExecutorTasksCanSerializeRegionChunks() throws Exception {
        LevelChunk chunk = level.getChunk(cx, cz);
        var viaServer = MinecraftServer.getServer().submit(() -> ChunkSerializer.write(level, chunk));
        var viaChunkSource = CompletableFuture.supplyAsync(() -> ChunkSerializer.write(level, chunk), level.getChunkSource().mainThreadProcessor);
        for (int i = 0; i < 100 && !(viaServer.isDone() && viaChunkSource.isDone()); i++) server.tick(1);
        assertEquals(cx, viaServer.get(10, TimeUnit.SECONDS).getInt("xPos"));
        assertEquals(cz, viaChunkSource.get(10, TimeUnit.SECONDS).getInt("zPos"));
    }

    // ---- AxGraves

    /** AxGraves BlockSetterImpl(1.21 R1): 비동기 스레드에서 청크 섹션·하이트맵을 직접 쓰고, 받는 플레이어를 찾고, 마무리를 서버에 맡긴다. */
    @Test
    void axgravesWritesSectionsFromAWorkerThread() throws Exception {
        BlockPos p = at.above(3);
        var gold = Blocks.GOLD_BLOCK.defaultBlockState();
        CompletableFuture<Object[]> job = CompletableFuture.supplyAsync(() -> {
            LevelChunk chunk = level.getChunk(p.getX() >> 4, p.getZ() >> 4);
            int idx = chunk.getSectionIndex(p.getY());
            var section = chunk.getSection(idx);
            section.setBlockState(p.getX() & 15, p.getY() & 15, p.getZ() & 15, gold, false);
            chunk.heightmaps.get(Heightmap.Types.MOTION_BLOCKING).update(p.getX() & 15, p.getY(), p.getZ() & 15, gold);
            chunk.setUnsaved(true);
            var readBack = section.getBlockState(p.getX() & 15, p.getY() & 15, p.getZ() & 15);
            var holder = level.getChunkSource().chunkMap.getVisibleChunkIfPresent(ChunkPos.asLong(chunk.getPos().x, chunk.getPos().z));
            var players = holder.playerProvider.getPlayers(holder.getPos(), false);
            Object[] out = {readBack, players, holder.getPos().longKey};
            // 마무리를 서버(전역 스레드)에 맡기고 기다린다 — 어댑터는 빛 갱신을 이렇게 넘긴다
            MinecraftServer.getServer().executeBlocking(() -> out[2] = ((Long) out[2]) + 0L);
            return out;
        }, pool);
        // 비동기 스레드가 서버 일을 기다리는 동안 틱을 돌려 준다
        for (int i = 0; i < 100 && !job.isDone(); i++) server.tick(1);
        Object[] r = job.get(10, TimeUnit.SECONDS);
        assertEquals(gold, r[0], "쓴 스레드는 자기 쓰기를 바로 읽는다");
        assertFalse(((java.util.List<?>) r[1]).isEmpty(), "받는 플레이어: 접속한 시험 플레이어");
        assertEquals(ChunkPos.asLong(cx, cz), r[2]);
        server.tick(3);   // 주인이 일지를 재생한다
        assertEquals(gold, on(() -> level.getBlockState(p)), "주인 스레드가 보는 서버 청크에도 들어갔다");
        on(() -> {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            return null;
        });
    }

    @Test
    void chunkPosKeepsItsLongKey() {
        assertEquals(ChunkPos.asLong(3, -4), new ChunkPos(3, -4).longKey);
        assertEquals(ChunkPos.asLong(3, -4), new ChunkPos(ChunkPos.asLong(3, -4)).longKey);
        assertEquals(ChunkPos.asLong(1, 2), new ChunkPos(new BlockPos(20, 0, 40)).longKey);
    }

    @Test
    void serverSubmitRunsOnTheGlobalThreadAndCarriesFailures() throws Exception {
        var ms = MinecraftServer.getServer();
        var ok = ms.submit(() -> 42);
        var bad = ms.submit((Runnable) () -> { throw new IllegalStateException("boom"); });
        for (int i = 0; i < 20 && !(ok.isDone() && bad.isDone()); i++) server.tick(1);
        assertEquals(42, ok.get(5, TimeUnit.SECONDS));
        var ex = assertThrows(java.util.concurrent.ExecutionException.class, () -> bad.get(5, TimeUnit.SECONDS));
        assertEquals("boom", ex.getCause().getMessage());
    }

    // ---- Geyser

    @Test
    void geyserReadsNmsBlockStatesAndSections() {
        BlockPos p = at.above(2);
        on(() -> {
            level.setBlock(p, Blocks.GOLD_BLOCK.defaultBlockState(), 3);
            return null;
        });
        server.tick(2);
        var block = (CraftBlock) world.getBlockAt(p.getX(), p.getY(), p.getZ());
        assertEquals(Blocks.GOLD_BLOCK.defaultBlockState(), on(block::getNMS));
        assertEquals(Blocks.GOLD_BLOCK.defaultBlockState().getFluidState(), on(block::getNMSFluid));
        LevelChunk chunk = level.getChunk(p.getX() >> 4, p.getZ() >> 4);
        var section = chunk.getSections()[chunk.getSectionIndex(p.getY())];
        assertFalse(section.hasOnlyAir());
        assertEquals(Blocks.GOLD_BLOCK.defaultBlockState(), section.getBlockState(p.getX() & 15, p.getY() & 15, p.getZ() & 15));
        on(() -> {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            return null;
        });
    }

    // ---- LagFixer

    @Test
    void lagfixerChangesDistancesThroughTheChunkSource() {
        int view = world.getViewDistance(), sim = world.getSimulationDistance();
        try {
            level.getChunkSource().setViewDistance(Math.max(3, view - 1));
            level.getChunkSource().setSimulationDistance(Math.max(3, sim - 1));
            assertEquals(Math.max(3, view - 1), world.getViewDistance());
            assertEquals(Math.max(3, sim - 1), world.getSimulationDistance());
        } finally {
            world.setViewDistance(view);
            world.setSimulationDistance(sim);
        }
    }

    // ---- Chunksmith

    /**
     * Chunksmith 의 쓰기 대기열 측정: {@code getChunkSource()} → 필드 {@code chunkMap} → 필드 {@code worker}. Paper 1.21.1(Moonrise)의 ChunkStorage 에는 {@code worker}
     * 필드가 없어 NoSuchFieldException 이고 플러그인은 그 측정을 끈다(-1) — Furnace 도 같다. 앞의 두 걸음은 닿아야 한다.
     */
    @Test
    void chunksmithReflectionStopsWhereRealPaperStops() throws Exception {
        Object handle = world.getClass().getMethod("getHandle").invoke(world);
        Object source = handle.getClass().getMethod("getChunkSource").invoke(handle);
        Field chunkMapField = field(source.getClass(), "chunkMap");
        chunkMapField.setAccessible(true);
        Object chunkMap = chunkMapField.get(source);
        assertNotNull(chunkMap);
        assertThrows(NoSuchFieldException.class, () -> field(chunkMap.getClass(), "worker"));
    }

    private static Field field(Class<?> c, String name) throws NoSuchFieldException {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            try {
                return k.getDeclaredField(name);
            } catch (NoSuchFieldException next) {
                // 상위로
            }
        }
        throw new NoSuchFieldException(name);
    }
}
