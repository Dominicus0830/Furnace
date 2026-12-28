// 메모리가 모자랄 때 틱하지 않는 청크를 압축해 두기: 압축해도 읽기·쓰기·저장본이 그대로인가, 풀린 뒤의 쓰기를 잃지 않는가.
package org.domi.furnace.server.world;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.light.ChunkLight;
import org.domi.furnace.server.maintenance.MemoryWatch;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.anvil.AnvilChunkCodec;
import org.domi.furnace.server.world.anvil.RegionFileStore;
import org.domi.furnace.server.world.gen.AnvilWorldSource;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ColdChunkTest {

    private static final BlockRegistry REG = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final int PLAINS = RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt").entries("minecraft:worldgen/biome").indexOf("minecraft:plains");

    /** 간접 4~8비트·직접 저장을 오가며, 아무 때나 압축해도 보통 배열과 같다. */
    @Test
    void storageMatchesPlainArrayUnderRandomFreezes() {
        for (int seed = 0; seed < 6; seed++) {
            Random r = new Random(seed);
            var s = new PaletteStorage(4096, 4, 8, 15, 0);
            int[] want = new int[4096];
            int froze = 0;
            for (int step = 0; step < 60; step++) {
                int kinds = new int[] {2, 12, 40, 200, 3000}[r.nextInt(step < 20 ? 2 : 5)];
                for (int n = r.nextInt(60); n > 0; n--) {   // 이어진 칸을 한 값으로 — 압축이 되게
                    int at = r.nextInt(4096), len = Math.min(4096 - at, 1 + r.nextInt(200)), v = r.nextInt(kinds);
                    for (int i = at; i < at + len; i++) {
                        s.set(i, v);
                        want[i] = v;
                    }
                }
                s.freeze();
                if (s.frozen()) froze++;
                PaletteStorage copy = r.nextBoolean() ? s.copy() : s.readCopy();
                assertEquals(s.frozen(), copy.frozen(), "사본은 압축본을 함께 가리킨다");
                if (r.nextBoolean()) copy.set(5, want[5] == 1 ? 2 : 1);   // 사본에 써도 원본은 그대로
                if (r.nextInt(3) == 0) assertEquals(want[77], s.get(77));
                if (r.nextInt(4) == 0) {   // 풀렸지만 안 바뀐 것은 앞 압축본으로 다시, 놓았으면 새로
                    if (r.nextBoolean()) s.dropPacked();
                    s.freeze();
                }
                if (r.nextInt(3) == 0) assertArrayEquals(want, s.unpack(), "seed " + seed + " step " + step);
            }
            assertArrayEquals(want, s.unpack());
            assertTrue(froze > 10, "압축된 적이 거의 없다: " + froze);
        }
    }

    /** 다른 스레드가 함께 풀어도 주인이 푼 뒤 쓴 칸을 잃지 않는다. */
    @Test
    void readersDoNotUndoOwnerWrites() throws Exception {
        var s = new PaletteStorage(4096, 4, 8, 15, 0);
        for (int i = 0; i < 4096; i++) s.set(i, i >> 8);
        var light = new ChunkLight();
        AtomicBoolean stop = new AtomicBoolean();
        AtomicReference<Throwable> bad = new AtomicReference<>();
        Thread[] readers = new Thread[3];
        for (int t = 0; t < readers.length; t++) {
            (readers[t] = new Thread(() -> {
                try {
                    while (!stop.get()) {
                        for (int i = 1; i < 4096; i += 97) if (s.get(i) != i >> 8) throw new AssertionError("칸 " + i);
                        if (ChunkLight.get(light.block(3), 5, 0, 5) != 9 && stopStarted.get()) throw new AssertionError("빛");
                    }
                } catch (Throwable e) {
                    bad.set(e);
                }
            })).start();
        }
        light.setBlock(5, -32, 5, 9);
        stopStarted.set(true);
        for (int round = 0; round < 20_000 && bad.get() == null; round++) {
            s.freeze();
            light.freeze();
            int v = round & 15;
            s.set(0, v);
            light.setBlock(1, -32, 1, v);
            assertEquals(v, s.get(0), "round " + round);
            assertEquals(v, light.blockAt(1, -32, 1), "round " + round);
        }
        stop.set(true);
        for (Thread t : readers) t.join();
        assertNull(bad.get());
    }

    private final AtomicBoolean stopStarted = new AtomicBoolean();

    /** region 이 틱하며 압축한다: 저장본이 바이트까지 같고, 저장본을 떠도 빛은 압축된 채고, 그 뒤 쓴 것이 저장된다. */
    @Test
    void regionFreezesIdleChunksWithoutChangingThem(@TempDir Path dir) throws Exception {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        var sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        ExecutorService io = Executors.newFixedThreadPool(2);
        var store = new RegionFileStore(dir);
        try {
            var codec = new AnvilChunkCodec(REG, PLAINS);
            var w = new World(new AnvilWorldSource(dir, store, codec, new SuperflatWorldSource(REG, PLAINS)), new ChunkWorkerPool(1), sched, 1, 16, 2, 2,
                    REG.directBits(), 7, io);
            ChunkPos cp = new ChunkPos(0, 0);
            w.awaitChunk(cp);
            w.startTicking();
            w.submitAtChunk(cp, r -> {
                Random rnd = new Random(1);
                int[] states = {B.defaultState("stone"), B.defaultState("diorite"), B.defaultState("glowstone"), ChunkSection.AIR};
                for (int i = 0; i < 400; i++) {
                    r.level().setBlock(new Pos(rnd.nextInt(16), -60 + rnd.nextInt(40), rnd.nextInt(16)), states[rnd.nextInt(4)], 2);
                }
                return null;
            }).get(60, TimeUnit.SECONDS);
            byte[] before = settled(codec, w, cp);

            assertFalse(frozen(w, cp), "힙이 넉넉하면 압축하지 않는다");
            MemoryWatch.filling(true);
            for (long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(60); !frozen(w, cp); Thread.sleep(20)) {
                assertTrue(System.nanoTime() < until, "압축되지 않는다");
            }
            MemoryWatch.filling(false);
            w.submitAtChunk(cp, r -> {
                ChunkColumn col = w.loadedChunk(0, 0);
                int layers = col.light().frozenLayers();
                assertTrue(layers > 0);
                assertArrayEquals(before, bytes(codec, w));
                assertEquals(layers, col.light().frozenLayers(), "저장본을 떠도 빛은 압축된 채다");
                r.level().setBlock(new Pos(3, -59, 3), B.defaultState("gold_block"), 2);
                assertEquals(B.defaultState("gold_block"), codec.fromNbt(codec.toNbt(ChunkSnapshot.forSave(0, 0, col))).getBlock(3, -59, 3));
                return null;
            }).get(60, TimeUnit.SECONDS);
        } finally {
            MemoryWatch.filling(false);
            io.shutdownNow();
            io.awaitTermination(30, TimeUnit.SECONDS);
            store.closeAll();
            sched.close();
        }
    }

    /** 빛 작업과 이웃 갱신이 끝나 저장본이 1초 동안 그대로일 때까지 기다린다. */
    private static byte[] settled(AnvilChunkCodec codec, World w, ChunkPos cp) throws Exception {
        byte[] last = null;
        for (long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(60); System.nanoTime() < until; Thread.sleep(1000)) {
            byte[] now = w.submitAtChunk(cp, r -> bytes(codec, w)).get(60, TimeUnit.SECONDS);
            if (java.util.Arrays.equals(last, now)) return now;
            last = now;
        }
        return fail("저장본이 계속 바뀐다");
    }

    private static byte[] bytes(AnvilChunkCodec codec, World w) {
        try {
            return NbtIo.toBytes(codec.toNbt(ChunkSnapshot.forSave(0, 0, w.loadedChunk(0, 0))), "");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static boolean frozen(World w, ChunkPos cp) throws Exception {
        return w.submitAtChunk(cp, r -> {
            ChunkColumn col = w.loadedChunk(0, 0);
            boolean any = false;
            for (ChunkSection s : col.sections()) any |= s.frozen();
            return any && col.light() != null && col.light().frozenLayers() > 0;
        }).get(60, TimeUnit.SECONDS);
    }
}
