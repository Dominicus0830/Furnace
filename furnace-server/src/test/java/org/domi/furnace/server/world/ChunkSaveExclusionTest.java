// 저장 안 함으로 둔 청크는 디스크에 안 쓰이고, 다시 켜면 그동안의 변경이 다음 저장에 실린다(World#chunkSaving).
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.nio.file.Path;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.sched.RegionPos;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.anvil.AnvilChunkCodec;
import org.domi.furnace.server.world.anvil.RegionFileStore;
import org.domi.furnace.server.world.gen.AnvilWorldSource;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChunkSaveExclusionTest {

    /** 디스크에 있는 그 청크의 (0, -61, 0) 칸. 저장이 없었으면 새로 생성한 값이 나온다. */
    private static int onDisk(Path dir, BlockRegistry reg, AnvilChunkCodec codec, int chunkX) throws Exception {
        RegionFileStore store = new RegionFileStore(dir);
        try {
            return new AnvilWorldSource(dir, store, codec, new SuperflatWorldSource(reg, 0)).generate(chunkX, 0).getBlock(0, -61, 0);
        } finally {
            store.closeAll();
        }
    }

    @Test
    void excludedChunkIsNotWrittenUntilSavingIsBackOn(@TempDir Path dir) throws Exception {
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        RegionFileStore store = new RegionFileStore(dir);
        AnvilChunkCodec codec = new AnvilChunkCodec(reg, 0);
        AnvilWorldSource src = new AnvilWorldSource(dir, store, codec, new SuperflatWorldSource(reg, 0));
        var io = Executors.newSingleThreadExecutor();
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        World w = new World(src, new ChunkWorkerPool(1), sched, sched.regionThreadCount(), 16, 5, 5, reg.directBits(), 7, io);
        RegionPos rp = new RegionPos(0, 0);
        w.awaitChunk(new ChunkPos(0, 0));
        w.awaitChunk(new ChunkPos(1, 0));
        int original = onDisk(dir, reg, codec, 1);

        w.chunkSaving(1, 0, false);
        sched.region(rp).execute(() -> {
            Region region = w.regionAt(rp);
            region.breakBlock(0, -61, 0);
            region.breakBlock(16, -61, 0);
            region.saveDirtyChunks();
        }).get();
        io.submit(() -> {}).get(10, TimeUnit.SECONDS);
        assertEquals(ChunkSection.AIR, onDisk(dir, reg, codec, 0));
        assertEquals(original, onDisk(dir, reg, codec, 1));
        assertNotEquals(ChunkSection.AIR, original);

        w.chunkSaving(1, 0, true);
        sched.region(rp).execute(() -> {
            Region region = w.regionAt(rp);
            region.tick();   // 다시 켠 청크를 저장 대상에 넣는 일이 그 region 에서 돈다
            region.saveDirtyChunks();
        }).get();
        io.submit(() -> {}).get(10, TimeUnit.SECONDS);
        assertEquals(ChunkSection.AIR, onDisk(dir, reg, codec, 1));
        io.shutdown();
        store.closeAll();
        sched.close();
    }
}
