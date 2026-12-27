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

    /** 아무도 안 보게 된 청크는 유예가 끝나기 전에 한 번 저장된다(강제로 꺼져도 플레이어 저장과 덜 어긋난다). 청크는 메모리에 남는다. */
    @Test
    void idleChunk_isSavedBeforeItsGraceEnds(@TempDir Path dir) throws Exception {
        assertTrue(savedWhileIdle(dir.resolve("a"), true, false), "유예 중에 저장된다");
        assertFalse(savedWhileIdle(dir.resolve("b"), false, false), "save-off 면 미리 쓰지 않는다");
        assertFalse(savedWhileIdle(dir.resolve("c"), true, true), "내릴 때 저장을 막을 수 있는 플러그인이 있으면 미리 쓰지 않는다");
    }

    /** 편집한 청크를 유예(100틱)보다 짧게 두었을 때 디스크에 있는가. */
    private static boolean savedWhileIdle(Path dir, boolean autosave, boolean unloadListener) throws Exception {
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        RegionFileStore store = new RegionFileStore(dir);
        AnvilWorldSource src = new AnvilWorldSource(dir, store, new AnvilChunkCodec(reg, 0), new SuperflatWorldSource(reg, 0));
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        var io = Executors.newFixedThreadPool(2);
        World w = new World(src, new ChunkWorkerPool(1), sched, 1, 16, 2, 2, reg.directBits(), 7, io);
        w.configurePersistence(1_000_000, 100);
        w.autosaveEnabled(autosave);
        var events = new org.domi.furnace.server.plugin.GameEvents() {
            @Override public boolean wantsChunkUnload() { return unloadListener; }
        };
        w.levelServices(new org.domi.furnace.server.block.LevelServices.Delegating(w.levelServices()) {
            @Override public org.domi.furnace.server.plugin.GameEvents gameEvents() { return events; }
        });
        boolean[] loaded = new boolean[1];
        sched.region(R00).execute(() -> {
            Region r = w.regionAt(R00);
            r.chunkAtBlocking(new ChunkPos(1, 0));
            r.breakBlock(16, -61, 0);
            for (int i = 0; i < 3 * Region.IDLE_SAVE_TICKS; i++) r.tick();
            loaded[0] = r.chunkLoaded(new ChunkPos(1, 0));
        }).get();
        io.shutdown();
        assertTrue(io.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS), "IO 풀 미종료");
        assertTrue(loaded[0], "유예 중이라 아직 메모리에 있다");
        RegionFileStore check = new RegionFileStore(dir);
        boolean saved = check.readChunk(1, 0) != null;
        if (saved) {
            var again = new AnvilWorldSource(dir, check, new AnvilChunkCodec(reg, 0), new SuperflatWorldSource(reg, 0));
            assertEquals(ChunkSection.AIR, again.generate(1, 0).getBlock(0, -61, 0), "편집까지 저장됐다");
        }
        check.closeAll();
        store.closeAll();
        sched.close();
        return saved;
    }
}
