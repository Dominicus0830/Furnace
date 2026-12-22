// 점검 묶음 마: 플러그인 저장 백엔드로 바꾼 추가 월드 — 청크·엔티티 묶음이 .mca 대신 백엔드에, level.dat 설명서에 키가 남아 다시 열 때 같은 백엔드,
// 키가 없으면 열지 않음, 백엔드 읽기 실패는 새로 생성으로 덮지 않음. 백엔드를 안 고른 월드는 바닐라 .mca 그대로.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.storage.ChunkStorage;
import org.domi.furnace.api.storage.MemoryChunkStorage;
import org.domi.furnace.api.storage.WorldStorageContext;
import org.domi.furnace.api.storage.WorldStorageProvider;
import org.domi.furnace.api.world.WorldCreator;
import org.domi.furnace.api.world.WorldGenerator;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.config.Config;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorldStorageBackendTest {

    @TempDir Path tmp;
    FurnaceSchedulerImpl sched;
    ServerCore core;
    Dimensions dims;
    WorldManager manager;
    BlockRegistry reg;

    /** 월드 이름 → 그 월드의 메모리 백엔드(다시 열어도 같은 것 — DB 처럼). */
    final Map<String, MemoryChunkStorage> databases = new ConcurrentHashMap<>();
    final List<WorldStorageContext> opened = new java.util.concurrent.CopyOnWriteArrayList<>();
    final java.util.concurrent.atomic.AtomicInteger closes = new java.util.concurrent.atomic.AtomicInteger();
    volatile WorldStorageProvider registered;

    @BeforeEach
    void setUp() {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp.resolve("world"), sched);
        dims = new Dimensions();
        dims.register(core.world());
        core.dimensions(dims);
        reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        RegistrySet registries = RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt");
        var io = TestServers.ioPool();
        manager = new WorldManager(new WorldManager.Parts(tmp, reg, ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"), registries,
                registries.indexOf("minecraft:worldgen/biome", "minecraft:plains"), 7, new ChunkWorkerPool(1), sched, null,
                Config.DEFAULT, false, io, io), dims, core.levelData(), "world");
        core.worldManager(manager);
        registered = ctx -> {
            opened.add(ctx);
            MemoryChunkStorage db = databases.computeIfAbsent(ctx.worldName(), n -> new MemoryChunkStorage());
            return new Delegating(db);
        };
        manager.hooks(new WorldManager.Hooks() {
            @Override public void attach(World w) { core.attachWorld(w); }
            @Override public WorldStorageProvider worldStorage(String key) { return "test:db".equals(key) ? registered : null; }
        });
    }

    @AfterEach
    void tearDown() {
        manager.closeAllForShutdown();
        sched.close();
    }

    /** 닫기를 세는 백엔드(내용은 메모리 DB 로). */
    final class Delegating implements ChunkStorage {
        final MemoryChunkStorage db;
        volatile boolean failReads;

        Delegating(MemoryChunkStorage db) { this.db = db; }

        @Override public byte[] read(Kind kind, int x, int z) throws java.io.IOException {
            if (failReads) throw new java.io.IOException("database is down");
            return db.read(kind, x, z);
        }
        @Override public void write(Kind kind, int x, int z, byte[] nbt) { db.write(kind, x, z, nbt); }
        @Override public void close() { closes.incrementAndGet(); }
    }

    private World create(WorldCreator c) throws Exception { return manager.create(c).get(120, TimeUnit.SECONDS); }

    private static Throwable cause(Throwable t) { return t instanceof ExecutionException && t.getCause() != null ? t.getCause() : t; }

    private int stoneId() { return reg.defaultStateId("minecraft:stone"); }

    private int blockAt(World w, int x, int y, int z) {
        ChunkPos cp = ChunkPos.ofBlock(x, z);
        w.awaitChunk(cp);
        return w.submitAtChunk(cp, r -> r.level().getBlockState(new Pos(x, y, z))).join();
    }

    private static boolean anyMca(Path dir) throws java.io.IOException {
        if (!Files.isDirectory(dir)) return false;
        try (var s = Files.list(dir)) {
            return s.anyMatch(p -> p.getFileName().toString().endsWith(".mca"));
        }
    }

    /** 플러그인이 저장된 청크를 직접 고치고 지우는 길: 백엔드 월드는 백엔드로, 지우기를 모르는 백엔드는 실패로 알리고 값을 남긴다. */
    @Test
    void storedChunksAreWrittenAndDeletedThroughTheBackend() throws Exception {
        World w = create(WorldCreator.named("direct").generator(WorldGenerator.VOID).storage("test:db").build());
        var tag = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        tag.putString("probe", "x");
        var out = new java.io.ByteArrayOutputStream();
        org.domi.furnace.server.net.io.nbt.NbtIo.write(new java.io.DataOutputStream(out), tag, "");
        byte[] nbt = out.toByteArray();
        w.writeStoredAsync(World.STORED_POI, 70, 70, nbt).get(60, TimeUnit.SECONDS);
        assertTrue(w.hasStored(World.STORED_POI, 70, 70));
        assertArrayEquals(nbt, w.readStoredBytesAsync(World.STORED_POI, 70, 70).get(60, TimeUnit.SECONDS));
        assertEquals("x", w.readStoredAsync(World.STORED_POI, 70, 70).get(60, TimeUnit.SECONDS).getString("probe"));
        var refused = assertThrows(ExecutionException.class, () -> w.writeStoredAsync(World.STORED_POI, 70, 70, null).get(60, TimeUnit.SECONDS));
        assertInstanceOf(java.io.UncheckedIOException.class, refused.getCause());
        assertTrue(w.hasStored(World.STORED_POI, 70, 70), "지우지 못한 값은 그대로");
        w.flushStoredAsync(World.STORED_POI).get(60, TimeUnit.SECONDS);
        assertFalse(anyMca(tmp.resolve("direct/poi")));
        MemoryChunkStorage db = databases.get("direct");
        db.delete(ChunkStorage.Kind.POI, 70, 70);
        assertFalse(db.contains(ChunkStorage.Kind.POI, 70, 70));
        // 내린 월드의 저장소는 다시 열지 않는다
        assertTrue(manager.unload(w, false).get(60, TimeUnit.SECONDS));
        assertNull(w.storedRegionFile(World.STORED_POI, 70, 70));
        assertThrows(ExecutionException.class, () -> w.writeStoredAsync(World.STORED_POI, 70, 70, nbt).get(60, TimeUnit.SECONDS));
        assertThrows(ExecutionException.class, () -> w.readStoredAsync(World.STORED_POI, 70, 70).get(60, TimeUnit.SECONDS));
    }

    @Test
    void backendWorldSavesToBackendAndReopensWithTheSameKey() throws Exception {
        World w = create(WorldCreator.named("arena").generator(WorldGenerator.VOID).seed(7L).storage("test:db").build());
        assertEquals(List.of(new WorldStorageContext("arena", "minecraft:arena", 7L, tmp.resolve("arena"))), opened, "월드 정보·차원 폴더");
        assertEquals(0, blockAt(w, 5, 70, 5));
        ChunkPos cp = ChunkPos.ofBlock(5, 5);
        assertTrue(w.submitAtChunk(cp, r -> r.level().setBlock(new Pos(5, 70, 5), stoneId(), 3)).join());
        assertTrue(manager.unload(w, true).get(60, TimeUnit.SECONDS));
        assertEquals(1, closes.get(), "세 저장소가 닫힌 뒤 백엔드는 한 번 닫힌다");

        MemoryChunkStorage db = databases.get("arena");
        assertTrue(db.contains(ChunkStorage.Kind.CHUNK, 0, 0), "청크가 백엔드에 저장된다");
        assertFalse(anyMca(tmp.resolve("arena/region")), "region/ 에 .mca 를 만들지 않는다");
        assertFalse(anyMca(tmp.resolve("arena/entities")));
        assertFalse(anyMca(tmp.resolve("arena/poi")));
        assertTrue(Files.isRegularFile(tmp.resolve("arena/level.dat")), "level.dat 는 디스크에 남는다");
        assertEquals("test:db", manager.storedCreator("arena").storage(), "설명서에 키가 남는다");

        // 저장된 설명서로 다시 — 같은 백엔드에서 읽는다
        World again = manager.load("arena").get(60, TimeUnit.SECONDS);
        assertEquals(2, opened.size());
        assertEquals(stoneId(), blockAt(again, 5, 70, 5), "백엔드에서 읽은 청크");

        // 키 없이 다시 부른 설명서도 이 폴더의 키를 쓴다(디스크로 몰래 열지 않는다)
        assertTrue(manager.unload(again, true).get(60, TimeUnit.SECONDS));
        World third = create(WorldCreator.named("arena").generator(WorldGenerator.VOID).build());
        assertEquals(3, opened.size());
        assertEquals(stoneId(), blockAt(third, 5, 70, 5));
        assertFalse(anyMca(tmp.resolve("arena/region")));
    }

    @Test
    void missingBackendKeyRefusesToOpen() throws Exception {
        var f = manager.create(WorldCreator.named("lost").generator(WorldGenerator.VOID).storage("test:nope").build());
        var e = assertInstanceOf(WorldManager.NeedsStorageException.class, cause(assertThrows(ExecutionException.class, () -> f.get(60, TimeUnit.SECONDS))));
        assertEquals("lost", e.world());
        assertEquals("test:nope", e.storage());
        assertNull(core.world("minecraft:lost"));

        // 백엔드 월드를 만든 뒤 그 플러그인이 빠지면 다시 열지 않는다
        World w = create(WorldCreator.named("gone").generator(WorldGenerator.VOID).storage("test:db").build());
        assertTrue(manager.unload(w, true).get(60, TimeUnit.SECONDS));
        registered = null;
        manager.hooks(new WorldManager.Hooks() {
            @Override public void attach(World x) { core.attachWorld(x); }
        });
        var again = manager.load("gone");
        assertInstanceOf(WorldManager.NeedsStorageException.class, cause(assertThrows(ExecutionException.class, () -> again.get(60, TimeUnit.SECONDS))));
        assertFalse(anyMca(tmp.resolve("gone/region")));
    }

    @Test
    void backendReadFailureDoesNotRegenerateOverTheData() throws Exception {
        long[] saved = org.domi.furnace.server.world.anvil.PluginChunkStorageAccess.retries(new long[0]);
        try {
            World w = create(WorldCreator.named("flaky").generator(WorldGenerator.VOID).storage("test:db").build());
            ChunkPos cp = new ChunkPos(10, 10);
            assertEquals(0, blockAt(w, 165, 70, 165));
            assertTrue(w.submitAtChunk(cp, r -> r.level().setBlock(new Pos(165, 70, 165), stoneId(), 3)).join());
            assertTrue(manager.unload(w, true).get(60, TimeUnit.SECONDS));
            byte[] before = databases.get("flaky").read(ChunkStorage.Kind.CHUNK, 10, 10);
            assertNotNull(before);

            World again = manager.load("flaky").get(60, TimeUnit.SECONDS);
            var backend = (Delegating) ((org.domi.furnace.server.world.gen.AnvilWorldSource) again.worldSource()).store().backend().backend();
            backend.failReads = true;
            var load = again.submitAtChunk(cp, r -> r.loadChunk(cp)).thenCompose(f -> f);
            var err = assertThrows(Exception.class, () -> load.get(60, TimeUnit.SECONDS));
            Throwable root = err;
            while (root.getCause() != null && !(root instanceof org.domi.furnace.server.world.anvil.StorageBackendException)) root = root.getCause();
            assertInstanceOf(org.domi.furnace.server.world.anvil.StorageBackendException.class, root, "새로 생성하지 않고 실패한다");
            assertNull(again.loadedChunk(10, 10));
            assertSame(before, databases.get("flaky").read(ChunkStorage.Kind.CHUNK, 10, 10), "백엔드의 청크를 덮지 않는다");

            backend.failReads = false;   // 백엔드가 돌아오면 다음 요청에 읽는다
            assertEquals(stoneId(), blockAt(again, 165, 70, 165));
        } finally {
            org.domi.furnace.server.world.anvil.PluginChunkStorageAccess.retries(saved);
        }
    }

    @Test
    void worldWithoutBackendKeepsVanillaRegionFiles() throws Exception {
        World w = create(WorldCreator.named("plain").generator(WorldGenerator.VOID).build());
        assertNull(((org.domi.furnace.server.world.gen.AnvilWorldSource) w.worldSource()).store().backend());
        blockAt(w, 1, 70, 1);
        assertTrue(w.submitAtChunk(new ChunkPos(0, 0), r -> r.level().setBlock(new Pos(1, 70, 1), stoneId(), 3)).join());
        assertTrue(manager.unload(w, true).get(60, TimeUnit.SECONDS));
        assertTrue(Files.isRegularFile(tmp.resolve("plain/region/r.0.0.mca")), "바닐라 지역 파일");
        assertTrue(opened.isEmpty());
        assertEquals("", manager.storedCreator("plain").storage());
    }

    @Test
    void worldSettingsReadStorageKeys() {
        var p = new java.util.Properties();
        p.setProperty("world-storage.overworld", " alpha:db ");
        p.setProperty("world-storage.the_end", "");
        var s = WorldSettings.from(p);
        assertEquals("alpha:db", s.storage("minecraft:overworld"));
        assertEquals("", s.storage("minecraft:the_nether"), "정하지 않으면 바닐라");
        assertEquals("", s.storage("minecraft:the_end"));
    }
}
