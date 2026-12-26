package org.domi.furnace.server.world;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.world.WorldCreator;
import org.domi.furnace.api.world.WorldGenerator;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.config.Config;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.gen.AnvilWorldSource;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/**
 * Paper World#isChunkGenerated·getLoadedChunks·save 의 서버 쪽: 생성 여부는 로드됐거나 디스크 청크 Status 가 full(덜 만든 청크는 false),
 * 로드된 청크 좌표 목록, 한 월드 저장(플레이어 없이 그 월드 청크를 디스크에).
 */
class ChunkGeneratedApiTest {
    @TempDir Path tmp;
    FurnaceSchedulerImpl sched;
    ServerCore core;
    WorldManager manager;

    @BeforeEach
    void setUp() {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp.resolve("world"), sched);
        var dims = new Dimensions();
        dims.register(core.world());
        core.dimensions(dims);
        var reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        var registries = RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt");
        var io = TestServers.ioPool();
        manager = new WorldManager(new WorldManager.Parts(tmp, reg, ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"), registries,
                registries.indexOf("minecraft:worldgen/biome", "minecraft:plains"), 7, new ChunkWorkerPool(1), sched, null,
                Config.DEFAULT, false, io, io), dims, core.levelData(), "world");
        core.worldManager(manager);
    }

    @AfterEach
    void tearDown() {
        manager.closeAllForShutdown();
        sched.close();
    }

    /** World#noiseSample 은 노이즈 생성기에서만 값이 있고(아래는 지형, 위는 공기), chunkLoadLevelNow 는 소유 스레드에서 로드 단계를 낸다. */
    @Test
    void noiseSampleAndChunkLoadLevel() throws Exception {
        var host = core.plugins();
        var h = host.createWorld(WorldCreator.named("nz").build()).get(60, TimeUnit.SECONDS);
        assertTrue(h.noiseSample(0, -60, 0).orElseThrow().finalDensity() > 0, "바닥은 지형");
        assertTrue(h.noiseSample(0, 300, 0).orElseThrow().finalDensity() < 0, "꼭대기는 공기");
        var none = host.createWorld(WorldCreator.named("vd").generator(WorldGenerator.VOID).build()).get(60, TimeUnit.SECONDS);
        assertTrue(none.noiseSample(0, -60, 0).isEmpty());
        World w = core.world("minecraft:nz");
        assertTrue(h.loadChunkAsync(40, 40, true).get(60, TimeUnit.SECONDS));
        var level = w.submitAtChunk(new ChunkPos(40, 40), r -> h.chunkLoadLevelNow(40, 40)).get(30, TimeUnit.SECONDS);
        assertNotEquals(org.domi.furnace.api.world.ChunkLoadLevel.UNLOADED, level);
        assertThrows(org.domi.furnace.api.concurrent.ThreadOwnershipException.class, () -> h.chunkLoadLevelNow(40, 40));
    }

    @Test
    void generatedMeansLoadedOrFullOnDisk() throws Exception {
        var host = core.plugins();
        var h = host.createWorld(WorldCreator.named("cg").generator(WorldGenerator.VOID).build()).get(60, TimeUnit.SECONDS);
        World w = core.world("minecraft:cg");
        assertFalse(h.isChunkGeneratedNow(40, 40));
        assertTrue(h.loadChunkAsync(40, 40, true).get(30, TimeUnit.SECONDS));
        assertTrue(h.isChunkGeneratedNow(40, 40), "로드된 청크");
        int[] coords = h.loadedChunkCoords();
        boolean found = false;
        for (int i = 0; i < coords.length; i += 2) found |= coords[i] == 40 && coords[i + 1] == 40;
        assertTrue(found, "로드된 좌표 목록에 있다");
        assertEquals(coords.length / 2, h.loadedChunkCount());

        var store = ((AnvilWorldSource) w.worldSource()).store();
        assertFalse(store.hasChunk(40, 40));
        var levelWrites = new java.util.concurrent.atomic.AtomicInteger();
        var save = new org.domi.furnace.server.maintenance.ServerSave(new org.domi.furnace.server.maintenance.ServerSave.Hooks() {
            @Override public java.util.List<World> worlds() { throw new AssertionError("한 월드 저장은 월드 목록을 보지 않는다"); }
            @Override public java.util.List<java.util.concurrent.CompletableFuture<Void>> requestPlayerSaves() { throw new AssertionError("플레이어는 저장하지 않는다"); }
            @Override public java.util.concurrent.Executor playerIo() { return Runnable::run; }
            @Override public void snapshotLevelData() { }
            @Override public void writeLevelData() { levelWrites.incrementAndGet(); }
        });
        core.onSaveWorld(save::saveWorld);
        h.save().get(60, TimeUnit.SECONDS);
        save.close();
        assertEquals(1, levelWrites.get(), "level.dat 을 쓴다");
        for (int i = 0; i < 200 && !store.hasChunk(40, 40); i++) Thread.sleep(25);   // 기록 줄에 넣은 뒤 디스크까지
        assertTrue(store.hasChunk(40, 40), "한 월드 저장이 로드된 청크를 쓴다");

        NbtCompound proto = new NbtCompound();
        proto.putInt("DataVersion", org.domi.furnace.api.GameVersion.DATA_VERSION);
        proto.putString("Status", "minecraft:features");
        store.writeChunk(50, 50, NbtIo.toBytes(proto, ""));

        assertTrue(manager.unload(w, true).get(60, TimeUnit.SECONDS));
        manager.load("cg").get(60, TimeUnit.SECONDS);
        var again = host.world("minecraft:cg");
        assertFalse(again.isChunkLoaded(40, 40));
        assertTrue(again.isChunkGeneratedNow(40, 40), "디스크에 완성된 청크");
        assertFalse(again.isChunkLoaded(40, 40), "확인만 하고 올리지 않는다");
        assertFalse(again.isChunkGeneratedNow(41, 40), "저장된 적 없다");
        assertFalse(again.isChunkGeneratedNow(50, 50), "덜 만든(Status features) 청크는 false");
    }
}
