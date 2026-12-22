// 점검 묶음 마: 저장소에 붙은 플러그인 백엔드 — 읽기·쓰기·있는지·내리기가 .mca 대신 백엔드로, 종류(region·entities·poi) 구분,
// 세 저장소가 닫힌 뒤 한 번 닫기, 읽기 실패는 재시도 뒤 StorageBackendException, 쓰기 실패는 IOException.
package org.domi.furnace.server.world.anvil;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import org.domi.furnace.api.storage.ChunkStorage;
import org.domi.furnace.api.storage.MemoryChunkStorage;
import org.domi.furnace.api.storage.WorldStorageContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PluginChunkStorageTest {

    @TempDir Path tmp;

    private static WorldStorageContext ctx(Path dir) { return new WorldStorageContext("w", "minecraft:w", 1L, dir); }

    @Test
    void storesRouteToBackendByKindAndCloseOnce() throws IOException {
        MemoryChunkStorage mem = new MemoryChunkStorage();
        AtomicInteger closes = new AtomicInteger(), flushes = new AtomicInteger();
        ChunkStorage counted = new ChunkStorage() {
            @Override public byte[] read(Kind k, int x, int z) { return mem.read(k, x, z); }
            @Override public void write(Kind k, int x, int z, byte[] nbt) { mem.write(k, x, z, nbt); }
            @Override public void flush() { flushes.incrementAndGet(); }
            @Override public void close() { closes.incrementAndGet(); }
        };
        var region = new RegionFileStore(tmp, "region");
        var ents = new RegionFileStore(tmp, "entities");
        var poi = new RegionFileStore(tmp, "poi");
        PluginChunkStorage.of("test:mem", counted, ctx(tmp)).bind(region, ents, poi);

        byte[] a = {10, 0, 0, 0}, b = {10, 0, 1, 0};
        region.writeChunk(3, -4, a);
        ents.writeChunk(3, -4, b);
        assertArrayEquals(a, region.readChunk(3, -4));
        assertArrayEquals(b, ents.readChunk(3, -4), "종류마다 따로");
        assertNull(poi.readChunk(3, -4));
        assertArrayEquals(a, region.readPayload(3, -4).decompress(), "압축하지 않은 본문으로 돌려준다");
        assertTrue(region.hasChunk(3, -4));
        assertFalse(region.hasChunk(0, 0));
        assertEquals(-1, region.peekChunk(3, -4), "IO 없이는 모른다");
        assertEquals(1, mem.size(ChunkStorage.Kind.CHUNK));
        assertEquals(1, mem.size(ChunkStorage.Kind.ENTITIES));
        assertFalse(Files.exists(tmp.resolve("region")), "지역 파일 폴더를 만들지 않는다");

        region.flush();
        ents.flush();
        assertEquals(2, flushes.get());
        region.closeAll();
        region.closeAll();
        ents.closeAll();
        assertEquals(0, closes.get(), "아직 열린 저장소가 있다");
        poi.closeAll();
        assertEquals(1, closes.get(), "셋 다 닫히면 한 번");
        assertThrows(IllegalStateException.class, () -> PluginChunkStorage.of("test:other", mem, ctx(tmp)).bind(region, null, null), "두 번 붙이지 않는다");
    }

    @Test
    void readFailuresAreRetriedThenReportedAndWriteFailuresAreIoErrors() throws IOException {
        long[] saved = PluginChunkStorageAccess.retries(new long[] {1, 1});
        try {
            AtomicInteger reads = new AtomicInteger();
            ChunkStorage flaky = new ChunkStorage() {
                @Override public byte[] read(Kind k, int x, int z) throws IOException {
                    if (reads.incrementAndGet() < 3) throw new IOException("timeout");
                    return new byte[] {10, 0, 0, 0};
                }
                @Override public void write(Kind k, int x, int z, byte[] nbt) { throw new IllegalStateException("read only"); }
            };
            var region = new RegionFileStore(tmp, "region");
            PluginChunkStorage.of("test:flaky", flaky, ctx(tmp)).bind(region, null, null);
            assertNotNull(region.readChunk(0, 0), "두 번 실패 뒤 세 번째에 읽힌다");
            assertEquals(3, reads.get());

            reads.set(-100);
            var e = assertThrows(StorageBackendException.class, () -> region.readChunk(0, 0), "재시도를 다 쓰면 실패(깨진 청크로 다루지 않는다)");
            assertInstanceOf(IOException.class, e.getCause());
            assertEquals(-97, reads.get(), "처음 + 재시도 2번");
            assertThrows(IOException.class, () -> region.writeChunk(0, 0, new byte[] {10, 0, 0, 0}), "쓰기 실패는 바닐라 쓰기 실패와 같은 IOException");
        } finally {
            PluginChunkStorageAccess.retries(saved);
        }
    }

    @Test
    void providerThatFailsOrReturnsNothingDoesNotOpen() {
        assertThrows(IOException.class, () -> PluginChunkStorage.open("test:x", c -> null, ctx(tmp)));
        assertThrows(IOException.class, () -> PluginChunkStorage.open("test:x", c -> { throw new IllegalStateException("no db"); }, ctx(tmp)));
    }
}
