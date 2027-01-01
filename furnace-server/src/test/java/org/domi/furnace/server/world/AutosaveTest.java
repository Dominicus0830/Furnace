// region 틱이 autosaveTicks마다 dirty 청크를 디스크에 저장하는지(공유 플래그 경쟁 없이) 검증
package org.domi.furnace.server.world;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Path;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import org.domi.furnace.api.sched.RegionPos;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.anvil.AnvilChunkCodec;
import org.domi.furnace.server.world.anvil.RegionFileStore;
import org.domi.furnace.server.world.gen.AnvilWorldSource;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AutosaveTest {

    private static void waitFor(BooleanSupplier condition, String description) throws Exception {
        long deadline = System.nanoTime() + 5_000_000_000L;
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) return;
            Thread.sleep(10);
        }
        fail("timeout waiting for " + description);
    }

    private static int loadBlock(Path dir, BlockRegistry reg, AnvilChunkCodec codec,
                                 int chunkX, int chunkZ, int blockX, int blockY, int blockZ) {
        RegionFileStore store = new RegionFileStore(dir);
        try {
            AnvilWorldSource src = new AnvilWorldSource(dir, store, codec, new SuperflatWorldSource(reg, 0));
            return src.generate(chunkX, chunkZ).getBlock(blockX, blockY, blockZ);
        } finally {
            try {
                store.closeAll();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
    }

    @Test
    void region_tracksOnlyDirtyChunks(@TempDir Path dir) throws Exception {
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        RegionFileStore store = new RegionFileStore(dir);
        AnvilChunkCodec codec = new AnvilChunkCodec(reg, 0);
        AnvilWorldSource src = new AnvilWorldSource(dir, store, codec, new SuperflatWorldSource(reg, 0));
        var io = Executors.newFixedThreadPool(2);
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 2);
        World w = new World(src, new ChunkWorkerPool(1), sched, sched.regionThreadCount(),
                16, 5, 5, reg.directBits(), 7, io);
        RegionPos rp = new RegionPos(0, 0);

        w.awaitChunk(new ChunkPos(0, 0));   // 운영 비동기 로드 경로(finishLoad)
        w.awaitChunk(new ChunkPos(1, 0));
        sched.region(rp).execute(() -> {
            Region region = w.regionAt(rp);
            region.breakBlock(0, -61, 0);
            assertEquals(2, region.dirtyChunkCount(), "새로 생성된 두 청크 모두 저장 대상(바닐라)");
            region.saveDirtyChunks();
            assertEquals(0, region.dirtyChunkCount());
        }).get();
        Thread.sleep(200);

        io.shutdown();
        store.closeAll();
        sched.close();
    }

    @Test
    void autosave_savesDirtyChunk_afterInterval(@TempDir Path dir) throws Exception {
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        RegionFileStore store = new RegionFileStore(dir);
        AnvilChunkCodec codec = new AnvilChunkCodec(reg, 0);
        AnvilWorldSource src = new AnvilWorldSource(dir, store, codec, new SuperflatWorldSource(reg, 0));
        var io = Executors.newFixedThreadPool(2);
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 2);
        World w = new World(src, new ChunkWorkerPool(1), sched, sched.regionThreadCount(),
                16, 5, 5, reg.directBits(), 7, io);
        w.configurePersistence(3, 100); // autosave 3틱마다, eviction grace 100틱
        RegionPos rp = new RegionPos(0, 0);
        // 편집 후 region을 3틱 → autosave가 dirty 청크 저장(종료 flush 없이).
        sched.region(rp).execute(() -> {
            Region region = w.regionAt(rp);
            region.breakBlock(0, -61, 0);
            for (int i = 0; i < 3; i++) region.tick();
            // 자동 저장은 틱마다 예산 안에서 나눠 한다(IO 밀림이면 다음 틱) — 비워질 때까지 몇 틱 더(상한)
            for (int i = 0; i < 200 && region.dirtyChunkCount() != 0; i++) region.tick();
            assertEquals(0, region.dirtyChunkCount(), "autosave tick should drain dirty chunk set");
        }).get();

        // 새 store는 매 poll마다 다시 열어 헤더 캐시가 외부 write를 놓치지 않게 한다.
        waitFor(() -> loadBlock(dir, reg, codec, 0, 0, 0, -61, 0) == ChunkSection.AIR,
                "autosave write for chunk 0,0");
        assertEquals(ChunkSection.AIR, loadBlock(dir, reg, codec, 0, 0, 0, -61, 0));
        io.shutdown(); store.closeAll(); sched.close();
    }

    /** 저장본에 실은 예약 틱 목록은 청크에 남지 않는다(남으면 다음 저장까지 메모리를 잡는다). 파일과 레벨에는 그대로 있다. */
    @Test
    void savedTickLists_areNotKeptOnTheChunk(@TempDir Path dir) throws Exception {
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        RegionFileStore store = new RegionFileStore(dir);
        AnvilChunkCodec codec = new AnvilChunkCodec(reg, 0);
        AnvilWorldSource src = new AnvilWorldSource(dir, store, codec, new SuperflatWorldSource(reg, 0));
        var io = Executors.newFixedThreadPool(2);
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 2);
        World w = new World(src, new ChunkWorkerPool(1), sched, sched.regionThreadCount(),
                16, 5, 5, reg.directBits(), 7, io);
        RegionPos rp = new RegionPos(0, 0);
        int stone = org.domi.furnace.server.block.Blocks.get().block("minecraft:stone");
        sched.region(rp).execute(() -> {
            Region region = w.regionAt(rp);
            region.breakBlock(0, -61, 0);
            var level = region.level();
            level.scheduleTick(new org.domi.furnace.server.block.Pos(3, -61, 4), stone, 40);
            ChunkColumn col = w.loadedChunk(0, 0);
            for (int round = 0; round < 2; round++) {   // 두 번째 저장도 빠뜨리지 않는다
                col.markDirty();
                region.markForSave(new ChunkPos(0, 0));
                assertEquals(0, region.saveDirtyChunks());
                assertTrue(col.extraNbt() == null || !col.extraNbt().contains("block_ticks") && !col.extraNbt().contains("fluid_ticks"));
                assertTrue(level.hasChunkTicks(0, 0));
            }
        }).get();
        w.ioBarrier().get(5, java.util.concurrent.TimeUnit.SECONDS);
        var root = org.domi.furnace.server.net.io.nbt.NbtIo.read(store.readChunk(0, 0));
        var ticks = (org.domi.furnace.server.net.io.nbt.NbtList) root.tags().get("block_ticks");
        assertEquals(1, ticks.items().size());
        assertEquals("minecraft:stone", ((org.domi.furnace.server.net.io.nbt.NbtCompound) ticks.items().get(0)).getString("i"));
        io.shutdown(); store.closeAll(); sched.close();
    }

    /** 저장본에 이미 있는 예약만 남은 청크는 내릴 때 다시 저장하지 않는다. 저장한 뒤에 넣은 예약이 있으면 바뀐 블록이 없어도 저장한다. */
    @Test
    void unloadingChunk_writesPendingTicks_onlyWhenTheyChangedSinceTheLastSave(@TempDir Path dir) throws Exception {
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        RegionFileStore store = new RegionFileStore(dir);
        AnvilWorldSource src = new AnvilWorldSource(dir, store, new AnvilChunkCodec(reg, 0), new SuperflatWorldSource(reg, 0));
        var io = Executors.newFixedThreadPool(2);
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(50_000_000L, 2);
        World w = new World(src, new ChunkWorkerPool(1), sched, sched.regionThreadCount(),
                16, 5, 5, reg.directBits(), 7, io);
        RegionPos rp = new RegionPos(0, 0);
        int stone = org.domi.furnace.server.block.Blocks.get().block("minecraft:stone");
        for (boolean added : new boolean[]{false, true}) {
            sched.region(rp).execute(() -> {
                Region region = w.regionAt(rp);
                region.breakBlock(0, added ? -62 : -61, 0);
                region.level().scheduleTick(new org.domi.furnace.server.block.Pos(3, -61, 4), stone, 4000);
                assertEquals(0, region.saveDirtyChunks());
                assertFalse(region.level().hasUnsavedTicks(0, 0));
            }).get();
            w.ioBarrier().get(5, java.util.concurrent.TimeUnit.SECONDS);
            store.clearChunk(0, 0);   // 이 뒤에 쓰면 다시 생긴다
            sched.region(rp).execute(() -> {
                Region region = w.regionAt(rp);
                ChunkColumn col = w.loadedChunk(0, 0);
                if (added) region.level().scheduleTick(new org.domi.furnace.server.block.Pos(5, -61, 4), stone, 4000);
                col.clearDirty();
                assertEquals(added, region.level().hasUnsavedTicks(0, 0));
                assertTrue(region.unloadChunkNow(0, 0));
            }).get();
            w.ioBarrier().get(5, java.util.concurrent.TimeUnit.SECONDS);
            byte[] written = store.readChunk(0, 0);
            if (!added) {
                assertNull(written, "바뀐 것이 없다");
            } else {
                var root = org.domi.furnace.server.net.io.nbt.NbtIo.read(written);
                assertEquals(2, ((org.domi.furnace.server.net.io.nbt.NbtList) root.tags().get("block_ticks")).items().size());
            }
        }
        io.shutdown(); store.closeAll(); sched.close();
    }
}
