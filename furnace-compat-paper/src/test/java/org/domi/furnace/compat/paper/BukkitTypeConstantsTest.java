package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** ItemType·BlockType 상수가 레지스트리의 그 객체인가. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitTypeConstantsTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void typeConstantsMatchRegistry() throws Exception {
        for (Class<?> type : new Class<?>[] {org.bukkit.inventory.ItemType.class, org.bukkit.block.BlockType.class}) {
            int count = 0;
            for (var f : type.getFields()) {
                if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                org.bukkit.Keyed value = (org.bukkit.Keyed) f.get(null);
                assertEquals("minecraft:" + f.getName().toLowerCase(java.util.Locale.ROOT), value.getKey().toString());
                var registry = type == org.bukkit.inventory.ItemType.class ? org.bukkit.Registry.ITEM : org.bukkit.Registry.BLOCK;
                assertSame(registry.get(value.getKey()), value);
                count++;
            }
            assertTrue(count > 1000, type.getSimpleName() + " " + count);
        }
    }
}
