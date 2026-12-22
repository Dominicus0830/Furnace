// 전역 빌림 구간(옛 주 스레드 코드)의 동기 청크 로드: Paper 처럼 안 올라온 청크를 만지면 그 자리에서 올린다(RegionBorrow.loadChunkForPrimary).
// 쥔(빌린) region 에 들어갈 청크도 기다리는 동안 그 요청·설치 작업을 돌려 서로 기다리지 않는다. 구간 밖·전역이 아닌 스레드는 올리지 않는다.
package org.domi.furnace.server.world;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.TimeUnit;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RegionBorrowChunkLoadTest {

    private FurnaceSchedulerImpl sched;
    private World w;

    @BeforeEach
    void setUp() {
        sched = new FurnaceSchedulerImpl(10_000_000L, 3);
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        w = new World(new SuperflatWorldSource(reg, 0), new ChunkWorkerPool(2), sched, 3, 4, 1, 2, 2,
                reg.directBits(), 7, java.util.concurrent.Executors.newSingleThreadExecutor(),
                java.util.concurrent.Executors.newSingleThreadExecutor());
        w.configurePersistence(Integer.MAX_VALUE, 2);
    }

    @AfterEach
    void tearDown() { sched.close(); }

    @Test
    void globalScopeLoadsAnUnloadedChunkInPlace_thenOwnsIt() throws Exception {
        assertFalse(w.isChunkLoaded(500, 0));
        String got = sched.global().submit(() -> {
            try (var access = sched.global().openRegionAccess()) {
                boolean loaded = RegionBorrow.loadChunkForPrimary(w, 500, 0);
                return loaded + "," + w.isChunkLoaded(500, 0) + "," + RegionBorrow.claimChunk(w, 500, 0);
            }
        }).get(15, TimeUnit.SECONDS);
        assertEquals("true,true,true", got, "Paper 처럼 그 자리에서 올리고 그 청크의 region 을 빌린다");
    }

    @Test
    void chunkJoiningAHeldRegionIsInstalledWhileWaiting() throws Exception {
        ChunkPos first = new ChunkPos(0, 0);
        w.submitAtChunk(first, r -> r.chunkAtBlocking(first)).get(5, TimeUnit.SECONDS);
        String got = sched.global().submit(() -> {
            try (var access = sched.global().openRegionAccess()) {
                boolean held = RegionBorrow.claimChunk(w, 0, 0);
                // 같은 구역의 이웃 청크 — 요청·설치가 이 스레드가 쥔(틱을 쉬는) region 으로 간다
                boolean loaded = RegionBorrow.loadChunkForPrimary(w, 1, 0);
                return held + "," + loaded + "," + w.isChunkLoaded(1, 0) + "," + (w.regionizer().ownerOf(1, 0) == w.regionizer().ownerOf(0, 0));
            }
        }).get(15, TimeUnit.SECONDS);
        assertEquals("true,true,true,true", got, "쥔 region 에 들어갈 청크도 기다리는 동안 설치해 서로 기다리지 않는다");
    }

    @Test
    void noLoadOutsideTheGlobalScope() throws Exception {
        assertFalse(sched.global().submit(() -> RegionBorrow.loadChunkForPrimary(w, 300, 0)).get(5, TimeUnit.SECONDS), "구간 밖 전역 스레드는 올리지 않는다");
        assertFalse(RegionBorrow.loadChunkForPrimary(w, 300, 0), "전역이 아닌 스레드는 올리지 않는다");
        Thread.sleep(100);
        assertFalse(w.isChunkLoaded(300, 0));
    }
}
