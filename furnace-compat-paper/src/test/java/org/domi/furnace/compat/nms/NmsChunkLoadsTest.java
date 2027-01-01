package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ca.spottedleaf.concurrentutil.executor.standard.PrioritisedExecutor.Priority;
import ca.spottedleaf.moonrise.common.util.ChunkSystem;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

/**
 * moonrise {@code ChunkSystem} 청크 불러오기(지도 플러그인이 청크마다 부르는 길)와 바닐라 {@code getChunkFuture} 의 단계 규칙: EMPTY 는 디스크에서 읽기만 한다
 * (월드에 올리지 않고 만들지 않는다), 저장된 청크는 ImposterProtoChunk, 올라온 청크는 그 LevelChunk, 없는 자리는 단계 EMPTY 인 빈 청크.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsChunkLoadsTest {

    @TempDir
    static Path tmp;

    FurnaceTestServer server;
    World world;
    ServerLevel level;

    @BeforeAll
    void start() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        server = FurnaceTestServer.builder().failFast(false).multiWorld(true).pluginJar(jar).start();
        world = new WorldCreator("maps").type(WorldType.FLAT).generateStructures(false).createWorld();   // 씨앗이 무작위라 마을 상자가 시험 청크에 걸릴 수 있다
        level = ((CraftWorld) world).getHandle();
    }

    @AfterAll
    void stop() { server.close(); }

    org.domi.furnace.api.world.World fw() { return ((CraftWorld) world).furnaceHandle(); }

    <T> T onOwner(int cx, int cz, java.util.concurrent.Callable<T> task) throws Exception {
        return fw().scheduler(new org.domi.furnace.api.world.BlockPos(cx << 4, 0, cz << 4)).submit(() -> {
            try {
                return task.call();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }).get(60, TimeUnit.SECONDS);
    }

    /** 청크를 만들고 (4, 70, 9) 에 다이아몬드 블록을 놓은 뒤 저장하며 내린다. 저장이 끝나기를 기다리지 않는다. */
    void storeAndUnload(int cx, int cz) throws Exception {
        assertTrue(fw().loadChunkAsync(cx, cz, true).get(60, TimeUnit.SECONDS));
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        onOwner(cx, cz, () -> {
            world.getBlockAt((cx << 4) + 4, 70, (cz << 4) + 9).setType(Material.DIAMOND_BLOCK);
            return null;
        });
        while (level.getChunkSource().hasChunk(cx, cz)) {   // 불러올 때 건 짧은 티켓이 풀린 뒤 내려간다
            assertTrue(System.nanoTime() < until, "내려가지 않는다");
            server.tick();   // 시험 서버의 시계는 손으로 돌린다(티켓은 게임 시간으로 풀린다)
            onOwner(cx, cz, () -> ((org.domi.furnace.server.plugin.WorldHandle) fw()).handle().regionizer().ownerOf(cx, cz) != null && world.unloadChunk(cx, cz));
        }
    }

    record Got<C>(C chunk, String thread) {}

    <C> CompletableFuture<Got<C>> call(Consumer<Consumer<C>> schedule) {
        CompletableFuture<Got<C>> out = new CompletableFuture<>();
        schedule.accept(c -> out.complete(new Got<>(c, Thread.currentThread().getName())));
        return out;
    }

    ChunkAccess load(int cx, int cz, boolean gen, ChunkStatus status, boolean addTicket) throws Exception {
        return this.<ChunkAccess>call(cb -> ChunkSystem.scheduleChunkLoad(level, cx, cz, gen, status, addTicket, Priority.NORMAL, cb)).get(60, TimeUnit.SECONDS).chunk();
    }

    /** 지도 플러그인은 올라온 청크를 잡아 두고 다른 스레드에서 직렬화한다 — 그 사이 내려가도 Paper 의 LevelChunk 처럼 그 내용이 읽혀야 한다. */
    @Test
    void heldChunkStaysReadableAfterUnload() throws Exception {
        int cx = 33, cz = 12;
        BlockPos chest = new BlockPos((cx << 4) + 6, 70, (cz << 4) + 9);
        assertTrue(fw().loadChunkAsync(cx, cz, true).get(60, TimeUnit.SECONDS));
        LevelChunk held = onOwner(cx, cz, () -> {
            world.getBlockAt(chest.getX(), 70, chest.getZ()).setType(Material.CHEST);
            return level.getChunk(cx, cz);
        });
        storeAndUnload(cx, cz);
        assertFalse(level.getChunkSource().hasChunk(cx, cz));
        assertSame(Blocks.CHEST, held.getBlockState(chest).getBlock());
        assertTrue(held.getBlockEntitiesPos().contains(chest));
        assertTrue(held.getBlockEntity(chest) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity);
        assertTrue(held.getAllStarts().isEmpty());
        assertTrue(held.getAllReferences().isEmpty());
        assertFalse(held.hasAnyStructureReferences());
        assertEquals(70, held.getHeight(Heightmap.Types.WORLD_SURFACE, 4, 9));
        assertTrue(held.getOrCreateHeightmapUnprimed(Heightmap.Types.MOTION_BLOCKING).getRawData().length > 0);
        assertTrue(held.getNoiseBiome(1, 17, 2) != null);
        assertFalse(held.isUnsaved());
    }

    @Test
    void emptyStageReadsAStoredChunkWithoutLoadingIt() throws Exception {
        int cx = 20, cz = -7;
        storeAndUnload(cx, cz);
        CompletableFuture<ChunkAccess> got = new CompletableFuture<>();
        ChunkSystem.scheduleChunkLoad(level, cx, cz, ChunkStatus.EMPTY, true, Priority.NORMAL, got::complete);   // 저장이 아직 줄에 있어도 새 내용이 보인다
        ImposterProtoChunk proto = assertInstanceOf(ImposterProtoChunk.class, got.get(60, TimeUnit.SECONDS));
        assertFalse(level.getChunkSource().hasChunk(cx, cz), "월드에 올리지 않는다");
        LevelChunk c = proto.getWrapped();
        assertEquals(cx, c.getPos().x);
        assertEquals(cz, c.getPos().z);
        assertSame(ChunkStatus.FULL, proto.getPersistedStatus());
        assertEquals(FullChunkStatus.FULL, c.getFullStatus());
        assertFalse(c.loaded);
        BlockPos diamond = new BlockPos((cx << 4) + 4, 70, (cz << 4) + 9);
        assertSame(Blocks.DIAMOND_BLOCK, c.getBlockState(diamond).getBlock());
        assertSame(Blocks.DIAMOND_BLOCK, proto.getBlockState(diamond).getBlock());
        int slot = c.getSectionIndex(70);
        assertFalse(c.getSections()[slot].hasOnlyAir());
        assertTrue(c.getSections()[slot + 2].hasOnlyAir());
        assertSame(Blocks.DIAMOND_BLOCK, c.getSections()[slot].getStates().copy().get(4, 70 & 15, 9).getBlock());
        assertEquals(71, c.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE).getFirstAvailable(4, 9));
        assertTrue(c.hasPrimedHeightmap(Heightmap.Types.WORLD_SURFACE));
        assertTrue(proto.getNoiseBiome(diamond.getX() >> 2, 70 >> 2, diamond.getZ() >> 2).is(net.minecraft.resources.ResourceLocation.parse("plains")));
        assertTrue(c.getBlockEntitiesPos().isEmpty());
        assertEquals(0L, c.getInhabitedTime());

        // 쓰기는 이 객체에만 남는다: 읽은 값은 바뀌고 다시 올린 월드의 청크는 그대로다
        c.setBlockState(diamond, Blocks.GOLD_BLOCK.defaultBlockState(), false);
        assertSame(Blocks.GOLD_BLOCK, c.getBlockState(diamond).getBlock());
        c.getSections()[slot].getStates().set(5, 0, 5, Blocks.STONE.defaultBlockState());
        assertSame(Blocks.STONE, c.getSections()[slot].getStates().get(5, 0, 5).getBlock());
        c.setUnsaved(true);
        assertTrue(fw().loadChunkAsync(cx, cz, false).get(60, TimeUnit.SECONDS));
        assertEquals(Material.DIAMOND_BLOCK, onOwner(cx, cz, () -> world.getBlockAt(diamond.getX(), 70, diamond.getZ()).getType()));
        assertSame(Blocks.GOLD_BLOCK, c.getBlockState(diamond).getBlock());
    }

    @Test
    void emptyStageOfAMissingChunkGeneratesNothing() throws Exception {
        int cx = 300, cz = 300;
        ChunkAccess c = load(cx, cz, true, ChunkStatus.EMPTY, true);
        assertSame(ChunkStatus.EMPTY, c.getPersistedStatus());
        assertFalse(c instanceof ImposterProtoChunk);
        assertFalse(c.hasPrimedHeightmap(Heightmap.Types.WORLD_SURFACE));
        assertEquals(24, c.getSections().length);
        assertTrue(c.getSections()[4].hasOnlyAir());
        assertTrue(c.getBlockState(new BlockPos(cx << 4, 60, cz << 4)).isAir());
        assertFalse(level.getChunkSource().hasChunk(cx, cz));
        // 만들지 않는 부탁: 못 미치면 null
        assertNull(load(cx, cz, false, ChunkStatus.FULL, true));
        assertNull(load(cx, cz, false, ChunkStatus.NOISE, true));
        assertNull(load(cx, cz, true, ChunkStatus.FULL, false), "티켓 없이는 불러오지 않는다");
        assertFalse(level.getChunkSource().hasChunk(cx, cz));
        // 바닐라 getChunkFuture 도 같은 규칙
        ChunkAccess f = level.getChunkSource().getChunkFuture(cx, cz, ChunkStatus.EMPTY, true).get(60, TimeUnit.SECONDS).orElse(null);
        assertSame(ChunkStatus.EMPTY, f.getPersistedStatus());
        assertFalse(level.getChunkSource().hasChunk(cx, cz));
    }

    @Test
    void loadedChunksComeBackAsTheLiveChunkOnItsOwner() throws Exception {
        int cx = -40, cz = 12;
        var full = this.<ChunkAccess>call(cb -> ChunkSystem.scheduleChunkLoad(level, cx, cz, ChunkStatus.FULL, true, Priority.HIGH, c -> {
            assertTrue(TickThread(cx, cz), "주인 스레드에서 부른다");
            cb.accept(c);
        })).get(60, TimeUnit.SECONDS).chunk();
        LevelChunk live = assertInstanceOf(LevelChunk.class, full);
        assertTrue(level.getChunkSource().hasChunk(cx, cz));
        assertTrue(live.loaded);
        assertSame(live, load(cx, cz, true, ChunkStatus.EMPTY, true));
        assertSame(live, load(cx, cz, true, ChunkStatus.SURFACE, false));
        assertTrue(ChunkSystem.hasAnyChunkHolders(level));
        assertTrue(ChunkSystem.getVisibleChunkHolders(level).stream().anyMatch(h -> h.getPos().x == cx && h.getPos().z == cz));
    }

    private boolean TickThread(int cx, int cz) { return ca.spottedleaf.moonrise.common.util.TickThread.isTickThreadFor(level, cx, cz); }

    @Test
    void tickingStateLoadsTheRingAroundTheChunk() throws Exception {
        int cx = 60, cz = 60;
        LevelChunk c = this.<LevelChunk>call(cb -> ChunkSystem.scheduleTickingState(level, cx, cz, FullChunkStatus.BLOCK_TICKING, true, Priority.NORMAL, cb))
                .get(60, TimeUnit.SECONDS).chunk();
        assertEquals(cx, c.getPos().x);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) assertTrue(level.getChunkSource().hasChunk(cx + dx, cz + dz));
        assertNull(this.<LevelChunk>call(cb -> ChunkSystem.scheduleTickingState(level, 900, 900, FullChunkStatus.FULL, false, Priority.NORMAL, cb))
                .get(60, TimeUnit.SECONDS).chunk());
        assertThrows(IllegalArgumentException.class,
                () -> ChunkSystem.scheduleTickingState(level, cx, cz, FullChunkStatus.INACCESSIBLE, true, Priority.NORMAL, x -> {}));
    }

    @Test
    void chunkTasksRunOnTheOwnerAndBadPrioritiesAreRejected() throws Exception {
        CompletableFuture<Boolean> owner = new CompletableFuture<>();
        ChunkSystem.scheduleChunkTask(level, 7, 7, () -> owner.complete(TickThread(7, 7)));
        assertTrue(owner.get(60, TimeUnit.SECONDS));
        assertThrows(IllegalArgumentException.class, () -> ChunkSystem.scheduleChunkTask(level, 7, 7, () -> {}, Priority.COMPLETING));
    }
}
