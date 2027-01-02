// 월드 보더 저장(1.21.10): level.dat 에는 옛 값(world_border)만 남았다가 차원별 data/world_border.dat 로 옮겨진다.
package org.domi.furnace.server.world.storage;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.WorldBorder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LevelDataBorderTest {

    private static LevelData fresh() {
        return LevelData.create("world", 1L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of("vanilla"), List.of());
    }

    @Test
    void newWorldHasNoBorderInLevelDat() {
        NbtCompound d = fresh().toNbt(0L);
        assertNull(d.tags().get("world_border"), "1.21.9 부터 보더는 차원별 data/world_border.dat");
        assertNull(d.tags().get("BorderSize"));
        assertNull(LevelData.fromNbt(d).legacyWorldBorder);
    }

    @Test
    void legacyBorderIsKeptUntilItHasBeenMoved() {
        LevelData a = fresh();
        a.legacyWorldBorder = new WorldBorder.Settings(12.5, -7.0, 0.75, 3.0, 8, 20, 300.0, 45_000L, 500.0);
        NbtCompound nbt = a.toNbt(0L);
        nbt.putString("Bukkit.Version", "x");
        LevelData b = LevelData.fromNbt(nbt);
        assertEquals(a.legacyWorldBorder, b.legacyWorldBorder);
        NbtCompound out = b.toNbt(1L);
        assertEquals(12.5, out.getCompound("world_border").tags().get("center_x"));
        assertEquals("x", out.getString("Bukkit.Version"));
        b.legacyWorldBorder = null;
        assertNull(b.toNbt(2L).tags().get("world_border"));
    }

    @Test
    void storageRoundTripOfRunningBorder(@TempDir Path dir) throws Exception {
        WorldBorder border = new WorldBorder();
        border.setCenter(100.0, 200.0);
        border.setWarningTime(1);
        border.lerpSizeBetween(1000.0, 100.0, 3_600_000L);
        BorderData.write(dir, border.createSettings());
        WorldBorder.Settings back = BorderData.read(dir);
        assertEquals(100.0, back.centerX());
        assertEquals(200.0, back.centerZ());
        assertEquals(100.0, back.sizeLerpTarget());
        assertEquals(1, back.warningTime());
        assertTrue(back.sizeLerpTime() > 3_000_000L && back.sizeLerpTime() <= 3_600_000L);
        WorldBorder restored = new WorldBorder();
        restored.applySettings(back);
        assertEquals(WorldBorder.Status.SHRINKING, restored.getStatus());
        assertEquals(100.0, restored.getLerpTarget());
    }

    @Test
    void incompleteLegacyBorderIsIgnored() {
        NbtCompound d = fresh().toNbt(0L);
        NbtCompound border = new NbtCompound();
        border.put("size", 10.0);
        d.putCompound("world_border", border);
        assertNull(LevelData.fromNbt(d).legacyWorldBorder, "바닐라 코덱처럼 키가 빠지면 읽지 않는다");
    }
}
