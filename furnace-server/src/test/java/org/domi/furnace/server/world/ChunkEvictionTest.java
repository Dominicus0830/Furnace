// 유휴 청크 퇴출: 구독 없는 미편집 청크는 버리고(저장 안 함), 편집된 청크는 저장한 뒤 퇴출하며, 구독 중인 청크는 보관한다
package org.domi.furnace.server.world;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;
import io.netty.channel.embedded.EmbeddedChannel;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.domi.furnace.api.sched.RegionPos;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.anvil.AnvilChunkCodec;
import org.domi.furnace.server.world.anvil.RegionFileStore;
import org.domi.furnace.server.world.gen.AnvilWorldSource;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChunkEvictionTest {

    private static final RegionPos R00 = new RegionPos(0, 0);

    @Test
    void idleChunks_areEvicted_editedOnesSavedFirst_subscribedOnesKept(@TempDir Path dir) throws Exception {
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        RegionFileStore store = new RegionFileStore(dir);
        AnvilWorldSource src = new AnvilWorldSource(dir, store, new AnvilChunkCodec(reg, 0), new SuperflatWorldSource(reg, 0));
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        var io = Executors.newFixedThreadPool(2);
        World w = new World(src, new ChunkWorkerPool(1), sched, 1, 16, 2, 2, reg.directBits(), 7, io);
        w.configurePersistence(1_000_000, 3);   // 자동 저장은 끄고(퇴출 경로만 본다) 퇴출 유예 3틱
        Player p = new Player(1, UUID.randomUUID(), "P", new ConcurrentEmbeddedChannel());
        ChunkPos clean = new ChunkPos(0, 0), edited = new ChunkPos(1, 0), watched = new ChunkPos(2, 0);
        w.subscribeChunk(watched, p);           // 계속 구독

        boolean[] has = new boolean[3];
        sched.region(R00).execute(() -> {
            Region r = w.regionAt(R00);
            r.chunkAtBlocking(clean);
            r.chunkAtBlocking(edited);
            r.breakBlock(16, -61, 0);            // edited 청크의 (0,-61,0) — 슈퍼플랫 풀 블록을 공기로
            r.chunkAtBlocking(watched);
            for (int i = 0; i < 10; i++) r.tick();   // 퇴출 유예(3틱) 경과
            has[0] = r.chunkLoaded(clean);
            has[1] = r.chunkLoaded(edited);
            has[2] = r.chunkLoaded(watched);
        }).get();
        // 퇴출 저장은 위 region 태스크 안의 tick()에서 이미 제출됐다 — IO 풀을 닫고 비워 결정적으로 기다린다(고정 sleep 금지).
        io.shutdown();
        assertTrue(io.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS), "IO 풀 미종료");

        assertFalse(has[0], "구독 없는 생성 청크 → 저장 후 퇴출");
        assertFalse(has[1], "구독 없는 편집 청크도 저장 후 퇴출");
        assertTrue(has[2], "구독 중인 청크는 보관");

        RegionFileStore check = new RegionFileStore(dir);
        assertNotNull(check.readChunk(0, 0), "새로 생성된 청크도 바닐라처럼 퇴출 전에 저장된다");
        assertNotNull(check.readChunk(1, 0), "편집된 청크는 퇴출 전에 저장된다");
        AnvilWorldSource reloaded = new AnvilWorldSource(dir, check, new AnvilChunkCodec(reg, 0), new SuperflatWorldSource(reg, 0));
        assertEquals(ChunkSection.AIR, reloaded.generate(1, 0).getBlock(0, -61, 0), "저장된 편집이 재로딩에서 보존돼야 한다");
        check.closeAll();
        store.closeAll();
        sched.close();
    }

    /** 청크 (1, 0) 을 편집하고 아무도 안 보게 둔 월드. 처음 블록은 (16, -61, 0) 의 슈퍼플랫 블록이다. */
    private static final class Idle implements AutoCloseable {
        final BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        final ChunkPos cp = new ChunkPos(1, 0);
        final Path dir;
        final RegionFileStore store;
        final FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        final java.util.concurrent.ExecutorService io = Executors.newFixedThreadPool(2);
        final World w;

        /** onUnload 가 null 이면 듣는 플러그인이 없다. 돌려주는 값은 저장하는가. */
        Idle(Path dir, java.util.function.Predicate<Region> onUnload) {
            this.dir = dir;
            store = new RegionFileStore(dir);
            w = new World(new AnvilWorldSource(dir, store, new AnvilChunkCodec(reg, 0), new SuperflatWorldSource(reg, 0)),
                    new ChunkWorkerPool(1), sched, 1, 16, 2, 2, reg.directBits(), 7, io);
            w.configurePersistence(1_000_000, 100);
            var events = new org.domi.furnace.server.plugin.GameEvents() {
                @Override public boolean wantsChunkUnload() { return onUnload != null; }
                @Override public boolean chunkUnload(String dimension, int cx, int cz) { return onUnload == null || onUnload.test(w.regionAt(R00)); }
            };
            w.levelServices(new org.domi.furnace.server.block.LevelServices.Delegating(w.levelServices()) {
                @Override public org.domi.furnace.server.plugin.GameEvents gameEvents() { return events; }
            });
        }

        /** region 스레드에서 돌리고, 그때까지 낸 저장이 끝나길 기다린다. */
        void run(java.util.function.Consumer<Region> job) throws Exception {
            sched.region(R00).execute(() -> job.accept(w.regionAt(R00))).get();
            w.ioBarrier().get(30, java.util.concurrent.TimeUnit.SECONDS);
        }

        void editAndIdle(int y, int ticks) throws Exception {
            run(r -> {
                r.chunkAtBlocking(cp);
                r.breakBlock(16, y, 0);
                for (int i = 0; i < ticks; i++) r.tick();
            });
        }

        /** 디스크의 그 칸이 공기인가. 청크가 디스크에 없으면 null. */
        Boolean airOnDisk(int y) throws Exception {
            RegionFileStore check = new RegionFileStore(dir);
            try {
                if (check.readChunk(1, 0) == null) return null;
                return new AnvilWorldSource(dir, check, new AnvilChunkCodec(reg, 0), new SuperflatWorldSource(reg, 0)).generate(1, 0).getBlock(0, y, 0) == ChunkSection.AIR;
            } finally {
                check.closeAll();
            }
        }

        @Override public void close() throws Exception {
            io.shutdown();
            assertTrue(io.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS), "IO 풀 미종료");
            store.closeAll();
            sched.close();
        }
    }

    private static final int EARLY = 3 * Region.IDLE_SAVE_TICKS, GONE = 120;   // 유예(100틱) 안 / 지난 뒤

    /** 아무도 안 보게 된 청크는 유예가 끝나기 전에 한 번 저장된다(강제로 꺼져도 플레이어 저장과 덜 어긋난다). 청크는 메모리에 남는다. */
    @Test
    void idleChunk_isSavedBeforeItsGraceEnds(@TempDir Path dir) throws Exception {
        for (boolean listener : new boolean[]{false, true}) {
            try (Idle t = new Idle(dir.resolve("" + listener), listener ? r -> true : null)) {
                t.editAndIdle(-61, EARLY);
                t.run(r -> assertTrue(r.chunkLoaded(t.cp), "유예 중이라 아직 메모리에 있다"));
                assertEquals(true, t.airOnDisk(-61), "편집까지 저장됐다, 듣는 플러그인 " + listener);
            }
        }
        try (Idle t = new Idle(dir.resolve("off"), null)) {
            t.w.autosaveEnabled(false);
            t.editAndIdle(-61, EARLY);
            assertNull(t.airOnDisk(-61), "save-off 면 미리 쓰지 않는다");
        }
    }

    /** 플레이어가 만진 청크는 누가 보고 있어도 곧 저장되고, 같은 청크는 10초 안에 다시 쓰지 않는다. */
    @Test
    void touchedChunk_isSavedWhileStillWatched(@TempDir Path dir) throws Exception {
        try (Idle t = new Idle(dir, null)) {
            Player p = new Player(2, UUID.randomUUID(), "W", new ConcurrentEmbeddedChannel());
            t.w.subscribeChunk(t.cp, p);   // 계속 본다 — 퇴출 경로로는 안 써진다
            t.run(r -> {
                r.chunkAtBlocking(t.cp);
                r.breakBlock(16, -61, 0);
                r.tick();
            });
            assertNull(t.airOnDisk(-61), "만지지 않은 편집은 자동 저장 몫");
            t.run(r -> {
                r.touchedByPlayer(17, 1);
                r.tick();
            });
            t.run(r -> r.breakBlock(16, -62, 0));
            t.run(r -> {
                r.touchedByPlayer(17, 1);
                r.tick();
            });
            assertEquals(true, t.airOnDisk(-61), "만진 청크는 곧 써진다");
            assertEquals(false, t.airOnDisk(-62), "10초 안의 다음 편집은 아직");
        }
    }

    /** 플레이어가 만지지 않아도 상자 내용이 바뀐 청크는 곧 저장된다(깔때기가 옆 청크로 옮긴 아이템이 한쪽만 써지지 않게). */
    @Test
    void containerChange_isSavedWithoutPlayer(@TempDir Path dir) throws Exception {
        try (Idle t = new Idle(dir, null)) {
            Player p = new Player(2, UUID.randomUUID(), "W", new ConcurrentEmbeddedChannel());
            t.w.subscribeChunk(t.cp, p);
            t.run(r -> {
                r.chunkAtBlocking(t.cp);
                r.placeBlock(17, -60, 1, t.reg.defaultStateId("minecraft:chest"));
                r.breakBlock(16, -61, 0);
                r.tick();
            });
            assertNull(t.airOnDisk(-61));
            t.run(r -> {
                r.markChestChanged(17, -60, 1);
                r.tick();
            });
            assertEquals(true, t.airOnDisk(-61), "내용이 바뀐 청크는 곧 써진다");
        }
    }

    /** 저장 앞에 플러그인 쪽 청크를 맞추다가 옆 청크의 용기가 바뀌어도(목록이 도는 중에 늘어도) 틱이 깨지지 않고 둘 다 저장된다. */
    @Test
    void savingOneChunk_mayQueueAnother(@TempDir Path dir) throws Exception {
        org.domi.furnace.server.plugin.InternalsImpl.installChunkMirrorOps();
        try (Idle t = new Idle(dir, null)) {
            Player p = new Player(2, UUID.randomUUID(), "W", new ConcurrentEmbeddedChannel());
            ChunkPos next = new ChunkPos(2, 0);
            t.w.subscribeChunk(t.cp, p);
            t.w.subscribeChunk(next, p);
            Object shim = new Object();
            t.run(r -> {
                r.chunkAtBlocking(next);
                ChunkColumn col = r.chunkAtBlocking(t.cp);
                r.breakBlock(16, -61, 0);
                col.attachViewHolder(shim, new org.domi.furnace.api.internal.ChunkInternals.ChunkMirror() {
                    @Override public boolean sync() {
                        r.breakBlock(32, -61, 0);
                        r.saveSoon(next);
                        return false;
                    }
                    @Override public void published(org.domi.furnace.api.internal.ChunkInternals.ChunkView view) {}
                    @Override public void unloaded() {}
                });
                r.touchedByPlayer(24, 8);
                r.saveSoon(new ChunkPos(0, 0));
                r.tick();
                r.tick();
            });
            java.lang.ref.Reference.reachabilityFence(shim);
            assertEquals(true, t.airOnDisk(-61));
            assertNotNull(t.store.readChunk(2, 0), "맞추는 동안 바뀐 옆 청크도 곧 써진다");
        }
    }

    /** 플러그인이 내릴 때 저장을 막으면(setSaveChunk(false)) 미리 저장한 것도 남지 않는다. */
    @Test
    void vetoedUnload_putsBackWhatWasOnDisk(@TempDir Path dir) throws Exception {
        boolean[] save = {false};
        try (Idle t = new Idle(dir, r -> save[0])) {
            t.editAndIdle(-61, EARLY);
            assertEquals(true, t.airOnDisk(-61));
            t.run(r -> { for (int i = 0; i < GONE; i++) r.tick(); assertFalse(r.chunkLoaded(t.cp)); });
            assertNull(t.airOnDisk(-61), "디스크에 없던 청크는 다시 없다");

            save[0] = true;
            t.editAndIdle(-61, GONE);
            assertEquals(true, t.airOnDisk(-61));
            save[0] = false;
            t.editAndIdle(-62, EARLY);
            assertEquals(true, t.airOnDisk(-62));
            t.editAndIdle(-63, EARLY);   // 유예 중에 다시 바뀌어 또 저장돼도 처음 것으로 되돌린다
            t.run(r -> { for (int i = 0; i < GONE; i++) r.tick(); assertFalse(r.chunkLoaded(t.cp)); });
            assertEquals(true, t.airOnDisk(-61), "앞서 저장된 편집은 남는다");
            assertEquals(false, t.airOnDisk(-62), "막은 편집은 없다");
            assertEquals(false, t.airOnDisk(-63), "막은 편집은 없다");
        }
    }

    /** 미리 저장한 뒤 save-all 이 지나갔으면 그 내용은 저장된 것이다 — 나중에 막아도 되돌리지 않는다. */
    @Test
    void vetoedUnload_keepsWhatSaveAllWrote(@TempDir Path dir) throws Exception {
        try (Idle t = new Idle(dir, r -> false)) {
            t.editAndIdle(-61, EARLY);
            t.run(Region::saveDirtyChunks);
            t.run(r -> { for (int i = 0; i < GONE; i++) r.tick(); assertFalse(r.chunkLoaded(t.cp)); });
            assertEquals(true, t.airOnDisk(-61));
        }
    }

    /** Paper 처럼 청크가 아직 올라와 있을 때 부르고 저장은 그 뒤라, 처리기가 바꾼 것도 저장된다. */
    @Test
    void unloadListener_seesTheLoadedChunkAndItsEditsAreSaved(@TempDir Path dir) throws Exception {
        int[] calls = {0};
        try (Idle t = new Idle(dir, r -> {
            calls[0]++;
            assertTrue(r.chunkLoaded(new ChunkPos(1, 0)));
            assertTrue(r.unloadChunkNow(1, 0), "처리기 안에서 또 내려도 이벤트가 되풀이되지 않는다");
            r.breakBlock(16, -62, 0);
            return true;
        })) {
            t.editAndIdle(-61, GONE);
            assertEquals(1, calls[0]);
            t.run(r -> assertFalse(r.chunkLoaded(t.cp)));
            assertEquals(true, t.airOnDisk(-61));
            assertEquals(true, t.airOnDisk(-62), "처리기의 편집");
        }
    }

    /** 처리기가 청크를 붙잡으면(티켓) 내리지 않는다. 놓으면 다음에 내린다. */
    @Test
    void unloadListener_mayKeepTheChunk(@TempDir Path dir) throws Exception {
        boolean[] keep = {true};
        try (Idle t = new Idle(dir, r -> { if (keep[0]) r.world().addTicket(1, 0, 0, 1L << 40); return true; })) {
            t.editAndIdle(-61, GONE);
            t.run(r -> assertTrue(r.chunkLoaded(t.cp), "붙잡힌 청크"));
        }
    }
}
