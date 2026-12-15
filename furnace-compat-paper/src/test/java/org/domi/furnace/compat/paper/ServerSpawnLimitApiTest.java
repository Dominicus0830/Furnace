package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.entity.SpawnCategory;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Paper Server#getSpawnLimit·getTicksPerSpawns·접속 제한·종료 문구 기본값(bukkit.yml 이 없을 때 Paper 기본). */
class ServerSpawnLimitApiTest {

    @Test
    void spawnLimitsAndTicksFollowCategory() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            var s = org.bukkit.craftbukkit.CraftServer.INSTANCE;
            assertEquals(70, s.getSpawnLimit(SpawnCategory.MONSTER));
            assertEquals(5, s.getSpawnLimit(SpawnCategory.AXOLOTL));
            assertEquals(400, s.getTicksPerSpawns(SpawnCategory.ANIMAL));
            assertEquals(1, s.getTicksPerSpawns(SpawnCategory.AMBIENT));
            assertThrows(IllegalArgumentException.class, () -> s.getSpawnLimit(SpawnCategory.MISC));
            assertThrows(IllegalArgumentException.class, () -> s.getTicksPerSpawns(null));
            assertEquals(4000L, s.getConnectionThrottle());
            assertEquals("Server closed", s.getShutdownMessage());
            assertEquals("update", s.getUpdateFolderFile().getName());
            assertFalse(s.shouldSendChatPreviews());
        }
    }
}
