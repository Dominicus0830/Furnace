// save-all·종료 저장이 메모리가 빠듯하거나 도중에 실패해도: 끝나고, 못 쓴 청크를 잃지 않고, 못 쓴 것을 다 썼다고 하지 않는다.
package org.domi.furnace.server.world;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.BarrelBlockEntity;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.anvil.AnvilChunkCodec;
import org.domi.furnace.server.world.anvil.RegionFileStore;
import org.domi.furnace.server.world.gen.AnvilWorldSource;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SaveSweepTest {

    private static final BlockRegistry REG = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final int PLAINS = RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt").entries("minecraft:worldgen/biome").indexOf("minecraft:plains");
    private static final int N = 6;

    @TempDir Path dir;
    private long retryMs;
    private long[] backoff;
    private FurnaceSchedulerImpl sched;
    private ExecutorService io;
    private RegionFileStore store, entityStore;
    private World w;

    @BeforeEach
    void open() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        retryMs = World.memoryRetryMs;
        backoff = World.saveRetryBackoffMs;
        World.memoryRetryMs = 1;
        World.saveRetryBackoffMs = new long[] {1, 1, 1};
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        io = Executors.newFixedThreadPool(2);
        store = new RegionFileStore(dir);
        entityStore = new RegionFileStore(dir, "entities");
        AnvilWorldSource src = new AnvilWorldSource(dir, store, new AnvilChunkCodec(REG, PLAINS), new SuperflatWorldSource(REG, PLAINS));
        src.entityStore(entityStore);
        w = new World(src, new ChunkWorkerPool(1), sched, 1, 16, 2, 2, REG.directBits(), 7, io);
        for (int x = 0; x < N; x++) for (int z = 0; z < N; z++) w.awaitChunk(new ChunkPos(x, z));
    }

    @AfterEach
    void close() throws Exception {
        World.memoryRetryMs = retryMs;
        World.saveRetryBackoffMs = backoff;
        io.shutdownNow();
        io.awaitTermination(30, TimeUnit.SECONDS);
        store.closeAll();
        entityStore.closeAll();
        sched.close();
    }

    private <T> T onRegion(java.util.function.Function<Region, T> f) throws Exception {
        return w.submitAtChunk(new ChunkPos(0, 0), f::apply).get(60, TimeUnit.SECONDS);
    }

    /** 저장본을 뜰 때마다 부르는 통. */
    private static final class Probe extends BarrelBlockEntity {
        final Runnable onSave;

        Probe(Pos pos, Runnable onSave) {
            super(pos, B.defaultState("barrel"));
            this.onSave = onSave;
        }

        @Override
        public NbtCompound saveWithFullMetadata() {
            onSave.run();
            return super.saveWithFullMetadata();
        }
    }

    private void place(int cx, int cz, Runnable onSave) throws Exception {
        onRegion(r -> {
            Pos p = new Pos(cx * 16 + 1, -50, cz * 16 + 1);
            r.level().setBlock(p, B.defaultState("barrel"), 3);
            w.loadedChunk(cx, cz).putBlockEntity(new Probe(p, onSave));
            r.markForSave(new ChunkPos(cx, cz));
            return null;
        });
    }

    private void assertOnDisk(int cx, int cz, boolean barrel) throws Exception {
        w.ioBarrier().get(60, TimeUnit.SECONDS);
        var codec = new AnvilChunkCodec(REG, PLAINS);
        var col = new AnvilWorldSource(dir, store, codec, new SuperflatWorldSource(REG, PLAINS)).generate(cx, cz);
        assertEquals(barrel ? B.defaultState("barrel") : ChunkSection.AIR, col.getBlock(1, -50, 1), "청크 " + cx + "," + cz);
        assertNotNull(store.readChunk(cx, cz), "디스크에 있다");
    }

    /** 저장하는 동안 청크가 끝없이 다시 바뀌어도 끝난다(예전엔 회차마다 그때의 dirty 를 다시 세어 쫓아갔다). */
    @Test
    void endsWhileChunksKeepChanging() throws Exception {
        w.ioBacklogLimit(0);   // 회차마다 하나씩만 넣는다
        AtomicBoolean stop = new AtomicBoolean();
        Runnable[] churn = new Runnable[1];
        churn[0] = () -> w.runAtChunk(new ChunkPos(0, 0), r -> {
            for (int x = 0; x < N; x++) for (int z = 0; z < N; z++) r.markForSave(new ChunkPos(x, z));
            if (!stop.get()) r.schedule(0, r2 -> churn[0].run(), 1);
        });
        churn[0].run();
        try {
            assertEquals(0, w.flushAllDrained(TimeUnit.SECONDS.toNanos(60)));
        } finally {
            stop.set(true);
        }
        w.ioBarrier().get(60, TimeUnit.SECONDS);
        for (int x = 0; x < N; x++) for (int z = 0; z < N; z++) assertNotNull(store.readChunk(x, z), x + "," + z);
    }

    /** 저장본을 뜨다 메모리가 모자랐던 청크는 자리가 나면 저장된다. */
    @Test
    void outOfMemoryWhileCapturing_isRetried() throws Exception {
        AtomicInteger fails = new AtomicInteger(5);
        place(2, 3, () -> { if (fails.getAndDecrement() > 0) throw new OutOfMemoryError("주입"); });
        assertEquals(0, w.flushAllDrained(TimeUnit.SECONDS.toNanos(60)));
        assertTrue(fails.get() < 0);
        assertOnDisk(2, 3, true);
        assertOnDisk(5, 5, false);
    }

    /** 끝내 못 뜬 청크는 못 썼다고 세고, dirty 로 남고, 나머지는 저장된다. */
    @Test
    void failingChunk_isCountedAndKeptDirty() throws Exception {
        place(2, 3, () -> { throw new IllegalStateException("주입"); });
        assertEquals(1, w.flushAllDrained(TimeUnit.SECONDS.toNanos(60)));
        assertTrue(this.<Boolean>onRegion(r -> w.loadedChunk(2, 3).dirty()));
        assertEquals(1, (int) this.<Integer>onRegion(Region::dirtyChunkCount));
        assertOnDisk(5, 5, false);
    }

    /** 메모리가 끝까지 안 나면 마감에 걸려 못 쓴 수를 돌려준다. */
    @Test
    void neverEnoughMemory_stopsAtTheDeadline() throws Exception {
        place(2, 3, () -> { throw new OutOfMemoryError("주입"); });
        assertTrue(w.flushAllDrained(TimeUnit.MILLISECONDS.toNanos(700), TimeUnit.SECONDS.toNanos(20)) > 0);
        assertTrue(this.<Boolean>onRegion(r -> w.loadedChunk(2, 3).dirty()));
    }

    /** 내리다가 저장본을 못 뜨면 청크와 엔티티가 그대로 남고, 다음에 온전히 저장된다. */
    @Test
    void outOfMemoryWhileUnloading_losesNothing() throws Exception {
        AtomicInteger fails = new AtomicInteger(1);
        place(2, 3, () -> { if (fails.getAndDecrement() > 0) throw new OutOfMemoryError("주입"); });
        onRegion(r -> {
            var e = new org.domi.furnace.server.entity.ArmorStand(r.level(), 900_001);
            e.setPos(40.5, -60, 56.5);
            r.level().addFreshEntity(e);
            return null;
        });
        assertThrows(OutOfMemoryError.class, () -> {
            try {
                onRegion(r -> r.unloadChunkNow(2, 3));
            } catch (java.util.concurrent.ExecutionException e) {
                throw e.getCause();
            }
        });
        assertEquals(1, (int) this.<Integer>onRegion(r -> r.level().entities().inChunk(2, 3).size()), "엔티티가 남아 있다");
        assertFalse(this.<Boolean>onRegion(r -> w.loadedChunk(2, 3).blockEntities().values().iterator().next().isRemoved()));
        assertTrue(this.<Boolean>onRegion(r -> r.unloadChunkNow(2, 3)));
        assertOnDisk(2, 3, true);
        var root = org.domi.furnace.server.net.io.nbt.NbtIo.read(entityStore.readChunk(2, 3));
        assertEquals(1, root.getList("Entities").size());
    }

    /** 레인에서 메모리가 모자라도 저장본을 놓지 않고 자리가 날 때까지 다시 한다. 다른 Error 도 실패로 알린다. */
    @Test
    void laneRetriesOutOfMemory() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        assertTrue(World.runWithRetry(() -> { if (calls.incrementAndGet() < 20) throw new OutOfMemoryError("주입"); }, "t"));
        assertEquals(20, calls.get());
        assertFalse(World.runWithRetry(() -> { throw new StackOverflowError(); }, "t"));
        int before = World.memoryPressure();
        Thread.sleep(1100);
        assertThrows(OutOfMemoryError.class, () -> World.awaitMemory(() -> { throw new OutOfMemoryError("주입"); }, "t"));
        assertTrue(World.memoryPressure() > before, "놓을 수 있는 것을 놓게 한다");
    }

    /** 종료 저장: 쓰기가 실패해 dirty 로 돌아온 청크를 한 번 더 쓴다. */
    @Test
    void shutdownFlush_savesAgainAfterAFailedWrite() throws Exception {
        store.closeAll();
        Path region = dir.resolve("region");
        if (Files.isDirectory(region)) {
            try (var s = Files.list(region)) { for (Path p : s.toList()) Files.delete(p); }
            Files.delete(region);
        }
        Files.writeString(region, "not a dir");   // 파일을 못 만든다
        Thread fix = new Thread(() -> {
            try {
                while (w.saveFailures() == 0) Thread.sleep(1);
                Files.delete(region);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        fix.start();
        assertEquals(0, w.flushForShutdown(TimeUnit.SECONDS.toNanos(30), TimeUnit.SECONDS.toNanos(60)));
        fix.join();
        assertTrue(w.saveFailures() > 0);
        for (int x = 0; x < N; x++) for (int z = 0; z < N; z++) assertNotNull(store.readChunk(x, z), x + "," + z);
    }

    /** 아무도 안 읽는 패킷 본문은 두 번 훑으면 놓고, 다시 만들면 바이트까지 같다. */
    @Test
    void idleBody_isDroppedAndRebuiltIdentically() throws Exception {
        ChunkPos cp = new ChunkPos(1, 1);
        byte[] a = w.serializedChunkBody(cp).get(60, TimeUnit.SECONDS);
        List<Boolean> seen = onRegion(r -> {
            ChunkColumn col = w.loadedChunk(1, 1);
            boolean first = col.cachedSerializedBody() == a;
            col.ageBody();
            boolean kept = col.cachedSerializedBody() == a;   // 읽었으니 다음 훑기에도 남는다
            col.ageBody();
            col.ageBody();
            return List.of(first, kept, col.cachedSerializedBody() == null);
        });
        assertEquals(List.of(true, true, true), seen);
        byte[] b = w.serializedChunkBody(cp).get(60, TimeUnit.SECONDS);
        assertNotSame(a, b);
        assertArrayEquals(a, b);
    }

    @Test
    void regionKeepsRunningAfterOutOfMemory() throws Exception {
        for (int i = 0; i < 5; i++) w.runAtChunk(new ChunkPos(0, 0), r -> { throw new OutOfMemoryError("시험"); });
        place(1, 1, () -> { });
        assertEquals(0, w.flushAllDrained(TimeUnit.SECONDS.toNanos(60)));
        assertOnDisk(1, 1, true);
    }

    @Test
    void idlePacketBodyIsDroppedAndRebuiltTheSame() throws Exception {
        ChunkPos cp = new ChunkPos(2, 2);
        byte[] before = w.serializedChunkBody(cp).get(60, TimeUnit.SECONDS);
        assertNotNull(onRegion(r -> w.loadedChunk(2, 2).cachedSerializedBody()), "보낸 본문은 한동안 다시 쓴다");
        assertNull(onRegion(r -> {
            ChunkColumn col = w.loadedChunk(2, 2);
            col.ageBody();
            col.ageBody();
            return col.cachedSerializedBody();
        }), "아무도 읽지 않으면 놓는다");
        assertArrayEquals(before, w.serializedChunkBody(cp).get(60, TimeUnit.SECONDS));
    }

    /** 힙이 많이 찼으면 받을 사람이 다 받은 본문을 곧바로 놓는다. 아직 기다리는 사람이 있거나, 여럿이 보는 청크거나, 힙이 넉넉하면 둔다. */
    @Test
    void deliveredBodyIsDroppedAtOnceWhileTheHeapIsFilling() throws Exception {
        ChunkPos cp = new ChunkPos(2, 2);
        var a = player(1);
        var b = player(2);
        var subA = w.subscribeChunk(cp, a);
        var subB = w.subscribeChunk(cp, b);
        byte[] body = w.serializedChunkBody(cp).get(60, TimeUnit.SECONDS);
        try {
            assertSame(body, deliver(cp, a, subA, true), "한 사람이 아직 못 받았다");
            assertSame(body, deliver(cp, b, subB, false), "힙이 넉넉하면 한동안 다시 쓴다");
            assertNull(deliver(cp, b, subB, true), "다 받았으면 놓는다");
            assertArrayEquals(body, w.serializedChunkBody(cp).get(60, TimeUnit.SECONDS));
            for (int i = 0; i < World.SHARED_BODY_VIEWERS; i++) w.subscribeChunk(cp, player(10 + i)).ready = true;
            assertNotNull(deliver(cp, a, subA, true), "여럿이 보는 청크는 다음 사람이 곧 받는다");
        } finally {
            org.domi.furnace.server.maintenance.MemoryWatch.filling(false);
        }
    }

    private static org.domi.furnace.server.entity.Player player(int eid) {
        return new org.domi.furnace.server.entity.Player(eid, java.util.UUID.randomUUID(), "P" + eid, new io.netty.channel.embedded.EmbeddedChannel());
    }

    private byte[] deliver(ChunkPos cp, org.domi.furnace.server.entity.Player p, World.Subscription sub, boolean filling) throws Exception {
        org.domi.furnace.server.maintenance.MemoryWatch.filling(filling);
        w.chunkDelivered(cp, p, sub);
        return onRegion(r -> w.loadedChunk(cp.x(), cp.z()).cachedSerializedBody());
    }
}
