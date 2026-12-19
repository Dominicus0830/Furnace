// level.dat Data.BukkitValues(Paper 월드 PDC): 처음엔 키 없음, 고치면 저장, 비우면 키 제거, 읽은 값 왕복.
package org.domi.furnace.server.world.storage;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.junit.jupiter.api.Test;

class LevelDataBukkitValuesTest {

    private static LevelData fresh() {
        return LevelData.create("world", 1L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of("vanilla"), List.of());
    }

    @Test
    void roundTripsAndRemovesWhenEmpty() {
        LevelData a = fresh();
        assertFalse(a.toNbt(0L).contains("BukkitValues"));
        a.bukkitValues().putString("plug:key", "v");
        NbtCompound saved = a.toNbt(0L);
        assertEquals("v", saved.getCompound("BukkitValues").tags().get("plug:key"));
        LevelData b = LevelData.fromNbt(saved);
        assertEquals("v", b.bukkitValues().tags().get("plug:key"));
        assertEquals("v", b.toNbt(1L).getCompound("BukkitValues").tags().get("plug:key"));
        b.bukkitValues().tags().clear();
        assertFalse(b.toNbt(2L).contains("BukkitValues"));
    }

    @Test
    void untouchedValuesAreKeptFromTheReadFile() {
        LevelData a = fresh();
        a.bukkitValues().putString("k", "x");
        LevelData b = LevelData.fromNbt(a.toNbt(0L));
        assertEquals("x", b.toNbt(1L).getCompound("BukkitValues").tags().get("k"));
    }
}
