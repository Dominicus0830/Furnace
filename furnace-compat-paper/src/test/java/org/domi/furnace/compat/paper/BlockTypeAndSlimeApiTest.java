package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.Bukkit;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** BlockType 아이템·블록 데이터 멤버와 Material 옛 이름 찾기(Paper CraftBlockType 과 같은 규칙). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BlockTypeAndSlimeApiTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void materialLegacyNameLookup() {
        assertEquals(Material.STONE, Material.getMaterial("STONE", true));
        assertNull(Material.getMaterial("stone", true));
    }
}
