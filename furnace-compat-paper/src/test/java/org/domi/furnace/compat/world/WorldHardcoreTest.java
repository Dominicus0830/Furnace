package org.domi.furnace.compat.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.bukkit.Bukkit;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** World#setHardcore — Paper 처럼 그 월드의 hardcore 만 바꾼다(난이도는 그대로). */
class WorldHardcoreTest {

    @Test
    void setHardcoreRoundTrip() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            var w = Bukkit.getWorlds().get(0);
            boolean before = w.isHardcore();
            var diff = w.getDifficulty();
            w.setHardcore(!before);
            assertEquals(!before, w.isHardcore());
            assertEquals(diff, w.getDifficulty());
            w.setHardcore(before);
            assertEquals(before, w.isHardcore());
        }
    }
}
