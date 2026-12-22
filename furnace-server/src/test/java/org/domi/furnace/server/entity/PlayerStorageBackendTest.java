// 점검 묶음 마 2부: 플러그인 플레이어 저장 백엔드 — playerdata·stats·advancements 가 파일 대신 백엔드로, 다른 폴더는 바닐라 파일 그대로,
// 읽기 실패는 빈 데이터로 시작해 덮지 않음(접속 읽기는 던지고, 저장은 실패, 통계·발전 과제는 이번 접속 동안 저장 안 함).
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.storage.MemoryPlayerStorage;
import org.domi.furnace.api.storage.PlayerStorage;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.stats.PlayerStats;
import org.domi.furnace.server.world.anvil.StorageBackendException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlayerStorageBackendTest {

    @TempDir Path tmp;
    Path world;
    long[] savedBackoff;

    /** 읽기를 켜고 끌 수 있는 메모리 백엔드. */
    static final class Flaky implements PlayerStorage {
        final MemoryPlayerStorage mem = new MemoryPlayerStorage();
        volatile boolean failReads;
        volatile boolean closed;

        @Override public byte[] read(Kind kind, UUID p) throws IOException {
            if (failReads) throw new IOException("database is down");
            return mem.read(kind, p);
        }
        @Override public void write(Kind kind, UUID p, byte[] d) { mem.write(kind, p, d); }
        @Override public List<UUID> list(Kind kind) { return mem.list(kind); }
        @Override public long lastModified(Kind kind, UUID p) { return mem.lastModified(kind, p); }
        @Override public void close() { closed = true; }
    }

    Flaky db;

    @BeforeEach
    void setUp() {
        world = tmp.resolve("world");
        savedBackoff = PlayerStorages.readRetryBackoffMs;
        PlayerStorages.readRetryBackoffMs = new long[0];
        db = new Flaky();
        PlayerStorages.bind(world, "test:players", db);
    }

    @AfterEach
    void tearDown() throws IOException {
        PlayerStorages.closeAndUnbind();
        PlayerStorages.readRetryBackoffMs = savedBackoff;
    }

    private static ItemStack[] slots() {
        ItemStack[] s = new ItemStack[46];
        java.util.Arrays.fill(s, ItemStack.EMPTY);
        return s;
    }

    @Test
    void playerDataGoesToTheBackend() throws Exception {
        UUID id = UUID.randomUUID();
        assertFalse(PlayerData.exists(world, id));
        assertNull(PlayerData.load(world, id));
        PlayerData.save(world, id, 3.5, 70, -2.5, 90f, 10f, true, slots());
        assertTrue(PlayerData.exists(world, id));
        assertEquals(List.of(id), PlayerData.datIds(world));
        assertEquals(List.of(id), PlayerData.knownIds(world));
        assertTrue(PlayerData.fileLastModified(world, id) > 0);
        var snap = PlayerData.load(world, id);
        assertEquals(3.5, snap.x());
        assertEquals(-2.5, snap.z());
        assertEquals(90f, snap.yaw());
        var root = NbtIo.read(db.mem.read(PlayerStorage.Kind.DATA, id));
        assertEquals(org.domi.furnace.api.GameVersion.DATA_VERSION, ((Number) root.tags().get("DataVersion")).intValue(), "압축하지 않은 바닐라 NBT");
        assertFalse(Files.exists(world.resolve("playerdata")), "playerdata 폴더를 만들지 않는다");

        assertEquals(PlayerData.EditResult.EDITED, PlayerData.editBukkitValues(world, id, () -> true, v -> v.putString("p:k", "v")));
        assertTrue(PlayerData.readRoot(world, id).tags().containsKey("BukkitValues"));
    }

    @Test
    void otherFoldersKeepVanillaFiles() throws Exception {
        Path other = tmp.resolve("other");
        UUID id = UUID.randomUUID();
        PlayerData.save(other, id, 1, 2, 3, 0f, 0f, true, slots());
        assertTrue(Files.isRegularFile(other.resolve("playerdata").resolve(id + ".dat")));
        assertTrue(db.mem.list(PlayerStorage.Kind.DATA).isEmpty());
    }

    @Test
    void readFailureNeverStartsFreshOverTheStoredPlayer() throws Exception {
        UUID id = UUID.randomUUID();
        PlayerData.save(world, id, 3.5, 70, -2.5, 0f, 0f, true, slots());
        byte[] stored = db.mem.read(PlayerStorage.Kind.DATA, id);
        db.failReads = true;
        assertThrows(StorageBackendException.class, () -> PlayerData.load(world, id), "접속 읽기는 실패(빈 플레이어로 들이지 않는다)");
        assertThrows(StorageBackendException.class, () -> PlayerData.save(world, id, 0, 0, 0, 0f, 0f, true, slots()), "바탕을 못 읽으면 저장하지 않는다");
        assertSame(stored, db.mem.read(PlayerStorage.Kind.DATA, id), "백엔드의 데이터를 덮지 않는다");
        db.failReads = false;
        assertEquals(3.5, PlayerData.load(world, id).x());
    }

    @Test
    void statsGoToTheBackendAndAreNotOverwrittenAfterAFailedRead() throws Exception {
        UUID id = UUID.randomUUID();
        PlayerStats a = new PlayerStats(world, id);
        a.set("minecraft:jump", 7);
        a.save();
        String json = new String(db.mem.read(PlayerStorage.Kind.STATS, id), StandardCharsets.UTF_8);
        assertTrue(json.contains("\"minecraft:jump\":7"), json);
        assertFalse(Files.exists(world.resolve("stats")));
        assertEquals(7, new PlayerStats(world, id).get("minecraft:jump"));

        db.failReads = true;
        PlayerStats broken = new PlayerStats(world, id);
        db.failReads = false;
        assertEquals(0, broken.get("minecraft:jump"));
        broken.set("minecraft:jump", 1);
        broken.save();
        assertEquals(7, new PlayerStats(world, id).get("minecraft:jump"), "읽지 못한 접속은 저장하지 않는다");
    }

    @Test
    void closeAndUnbindClosesOnce() throws IOException {
        PlayerStorages.closeAndUnbind();
        assertTrue(db.closed);
        assertNull(PlayerStorages.of(world));
        PlayerStorages.closeAndUnbind();
        PlayerStorages.bind(world, "test:players", db);   // tearDown 이 다시 닫는다
        assertThrows(IllegalStateException.class, () -> PlayerStorages.bind(world, "test:x", new MemoryPlayerStorage()));
    }
}
