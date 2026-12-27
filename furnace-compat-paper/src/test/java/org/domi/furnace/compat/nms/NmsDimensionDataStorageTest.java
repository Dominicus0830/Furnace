package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 차원 저장 데이터 읽기·거절(2026-12-17): 지금 판 파일(gzip·압축 없음)은 바닐라처럼 읽고, 옛 판 파일은 읽지 않으며 새로 만들거나 덮어쓰지 않고,
 * 서버가 주인인 이름은 거절한다. 쓰기(서버 저장 차례)는 전체 껍데기 시험 {@code LevelStorageShellTest}.
 */
class NmsDimensionDataStorageTest {

    static final class Counter extends SavedData {
        int value;

        static Counter load(CompoundTag tag) {
            Counter c = new Counter();
            c.value = tag.getInt("value");
            return c;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.putInt("value", value);
            return tag;
        }
    }

    static CompoundTag file(int value, int dataVersion) {
        CompoundTag data = new CompoundTag();
        data.putInt("value", value);
        CompoundTag root = new CompoundTag();
        root.put("data", data);
        root.putInt("DataVersion", dataVersion);
        return root;
    }

    @Test
    void readsCurrentVersionFilesLikeVanilla(@TempDir Path dir) throws Exception {
        NbtIo.writeCompressed(file(42, net.minecraft.SharedConstants.WORLD_VERSION), dir.resolve("gz.dat").toFile());
        NbtIo.write(file(7, net.minecraft.SharedConstants.WORLD_VERSION + 5), dir.resolve("raw.dat").toFile());
        var storage = new DimensionDataStorage(dir.toFile(), null);
        Counter gz = storage.get(Counter::load, "gz");
        assertEquals(42, gz.value);
        assertSame(gz, storage.computeIfAbsent(Counter::load, Counter::new, "gz"));
        assertEquals(7, storage.get(Counter::load, "raw").value);
        assertNull(storage.get(Counter::load, "missing"));
        Counter created = storage.computeIfAbsent(Counter::load, Counter::new, "missing");
        assertSame(created, storage.get(Counter::load, "missing"));
    }

    @Test
    void olderVersionFilesAreNotReadOrReplaced(@TempDir Path dir) throws Exception {
        Path old = dir.resolve("old.dat");
        NbtIo.writeCompressed(file(3, 3000), old.toFile());
        byte[] before = Files.readAllBytes(old);
        var storage = new DimensionDataStorage(dir.toFile(), null);
        assertNull(storage.get(Counter::load, "old"));
        assertThrows(UnsupportedNmsCall.class, () -> storage.computeIfAbsent(Counter::load, Counter::new, "old"));
        assertThrows(UnsupportedNmsCall.class, () -> storage.set("old", new Counter()));
        storage.save();   // 캐시에 null 만 있다 — 아무것도 쓰지 않는다
        assertTrue(java.util.Arrays.equals(before, Files.readAllBytes(old)));
    }

    @Test
    void serverOwnedNamesAreRefused(@TempDir Path dir) {
        var storage = new DimensionDataStorage(dir.toFile(), null);
        for (String id : new String[] {"raids", "raids_end", "idcounts", "map_3", "scoreboard", "command_storage_minecraft", "random_sequences", "chunks",
                "furnace_light_stale"}) {
            assertTrue(DimensionDataStorage.serverOwned(id), id);
            assertThrows(UnsupportedNmsCall.class, () -> storage.get(Counter::load, id), id);
            assertThrows(UnsupportedNmsCall.class, () -> storage.set(id, new Counter()), id);
        }
        assertTrue(!DimensionDataStorage.serverOwned("my_plugin_data"));
    }

    @Test
    void standaloneStorageKeepsDataInMemory() {
        var storage = new DimensionDataStorage(null, null);
        assertNull(storage.get(Counter::load, "x"));
        Counter c = storage.computeIfAbsent(Counter::load, Counter::new, "x");
        assertSame(c, storage.get(Counter::load, "x"));
        storage.furnaceSaveNow();
    }
}
